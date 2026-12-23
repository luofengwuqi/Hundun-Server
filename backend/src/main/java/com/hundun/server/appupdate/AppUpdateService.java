package com.hundun.server.appupdate;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hundun.server.appupdate.dto.AppUpdateView;
import com.hundun.server.common.AppProperties;
import com.hundun.server.common.BusinessException;
import com.hundun.server.common.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * 读取 ANDROID_UPDATE_DIR 下的 latest.json 与 APK。
 * 发布目录不提供目录列表；清单和 APK 均拒绝符号链接，APK 只按整数版本号映射固定文件名。
 */
@Service
public class AppUpdateService {

    private static final Logger log = LoggerFactory.getLogger(AppUpdateService.class);
    private static final String MANIFEST_FILE = "latest.json";
    private static final long MAX_MANIFEST_BYTES = 64 * 1024;
    private static final int MAX_VERSION_NAME_LENGTH = 128;
    private static final int MAX_NOTES_LENGTH = 2000;
    private static final int MAX_VERSION_CODE = 2147483647;
    private static final Pattern SHA256_PATTERN = Pattern.compile("^[0-9a-f]{64}$");

    private final Path releaseDir;
    private final ObjectMapper objectMapper;
    private final Object validationLock = new Object();
    private volatile CachedValidation cachedValidation;

    public AppUpdateService(AppProperties properties, ObjectMapper objectMapper) {
        this.releaseDir = Paths.get(properties.getAndroidUpdate().getDir()).toAbsolutePath().normalize();
        this.objectMapper = objectMapper;
    }

    /** 无发布目录或 latest.json 时返回 null；清单/APK 不一致时抛 503。 */
    public AppUpdateView latest() {
        try {
            ReleaseManifest manifest = readManifest();
            if (manifest == null) return null;
            Path apk = resolveApk(manifest.versionCode());
            validateApk(manifest, apk);
            return new AppUpdateView(
                    manifest.versionCode(),
                    manifest.versionName(),
                    manifest.minSupportedVersionCode(),
                    manifest.sha256(),
                    manifest.sizeBytes(),
                    "/api/app/download/" + manifest.versionCode(),
                    manifest.notes()
            );
        } catch (ReleaseUnavailableException ex) {
            log.error("Android update release unavailable reason={}", ex.getMessage());
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE, "更新服务暂不可用，请稍后再试。");
        }
    }

    /** 下载按版本号定位已发布文件；旧版本文件仍可下载，不要求仍是最新版本。 */
    public DownloadFile download(int versionCode) {
        if (versionCode <= 0) throw notFound();
        Path apk = resolveApk(versionCode);
        try {
            BasicFileAttributes attrs = Files.readAttributes(apk, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            if (attrs.isSymbolicLink() || !attrs.isRegularFile()) throw notFound();
            return new DownloadFile(apk, fileName(versionCode), attrs.size());
        } catch (IOException ex) {
            throw notFound();
        }
    }

    private ReleaseManifest readManifest() {
        if (!Files.exists(releaseDir) || !Files.isDirectory(releaseDir)) {
            return null;
        }
        Path manifestPath = releaseDir.resolve(MANIFEST_FILE).normalize();
        if (!manifestPath.startsWith(releaseDir)) {
            throw unavailable("清单路径越界");
        }
        if (!Files.exists(manifestPath, LinkOption.NOFOLLOW_LINKS)) {
            return null;
        }
        try {
            BasicFileAttributes attrs = Files.readAttributes(manifestPath, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            if (attrs.isSymbolicLink() || !attrs.isRegularFile()) {
                throw unavailable("latest.json 不是常规文件");
            }
            if (attrs.size() <= 0 || attrs.size() > MAX_MANIFEST_BYTES) {
                throw unavailable("latest.json 大小异常");
            }
            JsonNode root;
            try (InputStream input = Files.newInputStream(manifestPath)) {
                root = objectMapper.readTree(input);
            }
            if (root == null || !root.isObject()) {
                throw unavailable("latest.json 根节点不是对象");
            }
            return parseManifest(root);
        } catch (ReleaseUnavailableException ex) {
            throw ex;
        } catch (IOException ex) {
            throw unavailable("latest.json 读取失败");
        }
    }

    private ReleaseManifest parseManifest(JsonNode root) {
        int versionCode = requireInt(root, "versionCode", 1, MAX_VERSION_CODE);
        int minSupported = requireInt(root, "minSupportedVersionCode", 0, versionCode);
        String versionName = requireVersionName(root);
        String sha256 = requireSha256(root);
        long sizeBytes = requirePositiveLong(root, "sizeBytes");
        String notes = requireNotes(root);
        return new ReleaseManifest(versionCode, versionName, minSupported, sha256, sizeBytes, notes);
    }

    private static int requireInt(JsonNode root, String field, int min, int max) {
        JsonNode node = root.get(field);
        if (node == null || !node.isIntegralNumber() || !node.canConvertToInt()) {
            throw unavailable(field + " 不是有效整数");
        }
        int value = node.intValue();
        if (value < min || value > max) {
            throw unavailable(field + " 超出允许范围");
        }
        return value;
    }

    private static long requirePositiveLong(JsonNode root, String field) {
        JsonNode node = root.get(field);
        if (node == null || !node.isIntegralNumber() || !node.canConvertToLong()) {
            throw unavailable(field + " 不是有效整数");
        }
        long value = node.longValue();
        if (value <= 0) {
            throw unavailable(field + " 必须为正整数");
        }
        return value;
    }

    private static String requireVersionName(JsonNode root) {
        JsonNode node = root.get("versionName");
        if (node == null || !node.isTextual()) {
            throw unavailable("versionName 不是文本");
        }
        String value = node.textValue();
        if (value.isBlank() || value.length() > MAX_VERSION_NAME_LENGTH
                || value.codePoints().anyMatch(Character::isISOControl)
                || !value.equals(value.strip())) {
            throw unavailable("versionName 格式非法");
        }
        return value;
    }

    private static String requireSha256(JsonNode root) {
        JsonNode node = root.get("sha256");
        if (node == null || !node.isTextual() || !SHA256_PATTERN.matcher(node.textValue()).matches()) {
            throw unavailable("sha256 格式非法");
        }
        return node.textValue();
    }

    private static String requireNotes(JsonNode root) {
        JsonNode node = root.get("notes");
        if (node == null || !node.isTextual()) {
            throw unavailable("notes 不是文本");
        }
        String value = node.textValue();
        if (value.length() > MAX_NOTES_LENGTH || value.indexOf('\0') >= 0) {
            throw unavailable("notes 长度或内容非法");
        }
        return value;
    }

    private void validateApk(ReleaseManifest manifest, Path apk) {
        try {
            BasicFileAttributes attrs = Files.readAttributes(apk, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            if (attrs.isSymbolicLink() || !attrs.isRegularFile()) {
                throw unavailable("APK 缺失或不是常规文件");
            }
            if (attrs.size() != manifest.sizeBytes()) {
                throw unavailable("APK 大小与清单不一致");
            }
            long modified = attrs.lastModifiedTime().toMillis();
            Object fileKey = attrs.fileKey();
            synchronized (validationLock) {
                CachedValidation cached = cachedValidation;
                if (cached != null && cached.matches(apk, manifest, attrs.size(), modified, fileKey)) {
                    return;
                }
                String actualSha256 = sha256(apk);
                if (!MessageDigest.isEqual(
                        manifest.sha256().getBytes(StandardCharsets.US_ASCII),
                        actualSha256.getBytes(StandardCharsets.US_ASCII))) {
                    throw unavailable("APK SHA-256 与清单不一致");
                }
                cachedValidation = new CachedValidation(apk, manifest.versionCode(), manifest.sha256(),
                        manifest.sizeBytes(), modified, fileKey);
            }
        } catch (ReleaseUnavailableException ex) {
            throw ex;
        } catch (IOException ex) {
            throw unavailable("APK 读取失败");
        }
    }

    private static String sha256(Path file) throws IOException {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 不可用", ex);
        }
        try (InputStream input = Files.newInputStream(file)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) {
                digest.update(buffer, 0, read);
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private Path resolveApk(int versionCode) {
        Path candidate = releaseDir.resolve(fileName(versionCode)).normalize();
        if (!candidate.startsWith(releaseDir)) {
            throw unavailable("APK 路径越界");
        }
        return candidate;
    }

    private static String fileName(int versionCode) {
        return "hundun-server-" + versionCode + ".apk";
    }

    private static ReleaseUnavailableException unavailable(String reason) {
        return new ReleaseUnavailableException(reason);
    }

    private static BusinessException notFound() {
        return new BusinessException(ErrorCode.NOT_FOUND, "更新包不存在。");
    }

    public record DownloadFile(Path path, String fileName, long sizeBytes) {
    }

    private record ReleaseManifest(
            int versionCode,
            String versionName,
            int minSupportedVersionCode,
            String sha256,
            long sizeBytes,
            String notes
    ) {
    }

    private record CachedValidation(
            Path path,
            int versionCode,
            String sha256,
            long sizeBytes,
            long modifiedMillis,
            Object fileKey
    ) {
        boolean matches(Path candidate, ReleaseManifest manifest, long actualSize, long actualModified, Object actualKey) {
            return path.equals(candidate)
                    && versionCode == manifest.versionCode()
                    && sha256.equals(manifest.sha256())
                    && sizeBytes == manifest.sizeBytes()
                    && sizeBytes == actualSize
                    && modifiedMillis == actualModified
                    && Objects.equals(fileKey, actualKey);
        }
    }

    private static final class ReleaseUnavailableException extends RuntimeException {
        private ReleaseUnavailableException(String message) {
            super(message);
        }
    }
}
