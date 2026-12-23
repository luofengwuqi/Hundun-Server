package com.hundun.server.appupdate;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hundun.server.appupdate.dto.AppUpdateView;
import com.hundun.server.common.AppProperties;
import com.hundun.server.common.BusinessException;
import com.hundun.server.common.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AppUpdateServiceTest {

    @TempDir
    Path tempDir;

    private AppProperties properties;
    private AppUpdateService service;

    @BeforeEach
    void setUp() {
        properties = new AppProperties();
        properties.getAndroidUpdate().setDir(tempDir.toString());
        service = new AppUpdateService(properties, new ObjectMapper());
    }

    @Test
    void returnsNullWhenDirectoryOrManifestMissing() {
        assertNull(service.latest());

        properties.getAndroidUpdate().setDir(tempDir.resolve("missing").toString());
        AppUpdateService missingService = new AppUpdateService(properties, new ObjectMapper());
        assertNull(missingService.latest());
    }

    @Test
    void returnsValidatedRelease() throws Exception {
        byte[] apk = "fake-apk-bytes".getBytes(StandardCharsets.UTF_8);
        pathFor(2).toFile().getParentFile().mkdirs();
        Files.write(pathFor(2), apk);
        writeManifest(2, "1.0.1", 1, sha256(apk), apk.length, "修复手机端返回与布局问题");

        AppUpdateView view = service.latest();

        assertEquals(2, view.versionCode());
        assertEquals("1.0.1", view.versionName());
        assertEquals(1, view.minSupportedVersionCode());
        assertEquals(sha256(apk), view.sha256());
        assertEquals(apk.length, view.sizeBytes());
        assertEquals("/api/app/download/2", view.apkUrl());
        assertEquals("修复手机端返回与布局问题", view.notes());
    }

    @Test
    void rejectsMalformedManifest() throws Exception {
        Files.writeString(tempDir.resolve("latest.json"), "{not-json");
        assertUnavailable();
    }

    @Test
    void rejectsInvalidVersionFields() throws Exception {
        byte[] apk = "apk".getBytes(StandardCharsets.UTF_8);
        Files.write(pathFor(1), apk);
        String sha = sha256(apk);

        writeManifest(0, "1.0", 0, sha, apk.length, "");
        assertUnavailable();

        writeManifest(1, "1.0", 2, sha, apk.length, "");
        assertUnavailable();

        writeManifest(1, "1.0", 1, sha.toUpperCase(), apk.length, "");
        assertUnavailable();

        writeManifest(1, "1.0", 1, sha.substring(1), apk.length, "");
        assertUnavailable();

        writeManifest(1, "1.0", 1, sha, 0, "");
        assertUnavailable();

        writeManifest(1, "1.0", 1, sha, apk.length, "x".repeat(2001));
        assertUnavailable();

        writeManifest(1, " ", 1, sha, apk.length, "");
        assertUnavailable();
    }

    @Test
    void rejectsMissingOrMismatchedApk() throws Exception {
        byte[] apk = "apk".getBytes(StandardCharsets.UTF_8);
        writeManifest(2, "1.0.1", 1, sha256(apk), apk.length, "");
        assertUnavailable();

        Files.write(pathFor(2), apk);
        writeManifest(2, "1.0.1", 1, sha256(apk), apk.length + 1, "");
        assertUnavailable();

        writeManifest(2, "1.0.1", 1, "a".repeat(64), apk.length, "");
        assertUnavailable();
    }

    @Test
    void rejectsSymlinkEscapes() throws Exception {
        byte[] apk = "outside".getBytes(StandardCharsets.UTF_8);
        Path outside = tempDir.resolveSibling("outside-" + System.nanoTime() + ".apk");
        Files.write(outside, apk);
        try {
            Files.createSymbolicLink(pathFor(3), outside);
            writeManifest(3, "1.0.2", 1, sha256(apk), apk.length, "");
            assertUnavailable();

            Path linkedManifest = tempDir.resolve("manifest-source.json");
            writeManifestTo(linkedManifest, 3, "1.0.2", 1, sha256(apk), apk.length, "");
            Files.delete(tempDir.resolve("latest.json"));
            Files.createSymbolicLink(tempDir.resolve("latest.json"), linkedManifest);
            assertUnavailable();

            BusinessException downloadError = assertThrows(BusinessException.class, () -> service.download(3));
            assertEquals(ErrorCode.NOT_FOUND, downloadError.getErrorCode());
        } finally {
            Files.deleteIfExists(tempDir.resolve("latest.json"));
            Files.deleteIfExists(pathFor(3));
            Files.deleteIfExists(outside);
        }
    }

    @Test
    void downloadResolvesOnlyExistingVersionFiles() throws Exception {
        byte[] apk = "download-me".getBytes(StandardCharsets.UTF_8);
        Files.write(pathFor(7), apk);

        AppUpdateService.DownloadFile file = service.download(7);
        assertEquals(pathFor(7), file.path());
        assertEquals("hundun-server-7.apk", file.fileName());
        assertEquals(apk.length, file.sizeBytes());

        BusinessException missing = assertThrows(BusinessException.class, () -> service.download(8));
        assertEquals(ErrorCode.NOT_FOUND, missing.getErrorCode());
        BusinessException zero = assertThrows(BusinessException.class, () -> service.download(0));
        assertEquals(ErrorCode.NOT_FOUND, zero.getErrorCode());
    }

    private void assertUnavailable() {
        BusinessException error = assertThrows(BusinessException.class, () -> service.latest());
        assertEquals(ErrorCode.SERVICE_UNAVAILABLE, error.getErrorCode());
        assertEquals("更新服务暂不可用，请稍后再试。", error.getMessage());
    }

    private Path pathFor(int versionCode) {
        return tempDir.resolve("hundun-server-" + versionCode + ".apk");
    }

    private void writeManifest(int versionCode, String versionName, int minSupported,
                               String sha256, long sizeBytes, String notes) throws IOException {
        writeManifestTo(tempDir.resolve("latest.json"), versionCode, versionName, minSupported,
                sha256, sizeBytes, notes);
    }

    private void writeManifestTo(Path target, int versionCode, String versionName, int minSupported,
                                 String sha256, long sizeBytes, String notes) throws IOException {
        String json = """
                {
                  "versionCode": %d,
                  "versionName": "%s",
                  "minSupportedVersionCode": %d,
                  "sha256": "%s",
                  "sizeBytes": %d,
                  "notes": "%s"
                }
                """.formatted(versionCode, versionName, minSupported, sha256, sizeBytes, notes);
        Files.writeString(target, json, StandardCharsets.UTF_8);
    }

    private static String sha256(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }
}
