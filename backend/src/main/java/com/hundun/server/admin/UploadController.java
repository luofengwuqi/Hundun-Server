package com.hundun.server.admin;

import com.hundun.server.common.ApiResponse;
import com.hundun.server.common.AppProperties;
import com.hundun.server.common.BusinessException;
import com.hundun.server.common.CurrentUser;
import com.hundun.server.common.ErrorCode;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * 配图上传（D023）：只收 jpg/png/webp，≤ UPLOAD_MAX_MB；
 * 落盘 {dir}/{yyyy}/{MM}/{uuid}.{ext}，不用原文件名，避免路径穿越与重名覆盖。
 */
@RestController
@RequestMapping("/api/admin/uploads")
public class UploadController {

    private static final Map<String, String> FORMATS = Map.of(
            "image/jpeg", "jpeg", "image/png", "png", "image/webp", "webp");

    private final AppProperties properties;

    public UploadController(AppProperties properties) {
        this.properties = properties;
    }

    @PostMapping
    public ApiResponse<UploadResult> upload(@RequestParam("file") MultipartFile file) {
        CurrentUser.requireAdmin();

        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "没有收到文件");
        }
        long maxBytes = properties.getUpload().getMaxMb() * 1024L * 1024L;
        if (file.getSize() > maxBytes) {
            throw new BusinessException(ErrorCode.PAYLOAD_TOO_LARGE,
                    "文件不能超过 " + properties.getUpload().getMaxMb() + "MB");
        }
        String contentType = file.getContentType() == null
                ? ""
                : file.getContentType().toLowerCase(Locale.ROOT);
        String format = FORMATS.get(contentType);
        if (format == null) {
            throw new BusinessException(ErrorCode.UNSUPPORTED_MEDIA_TYPE, "只支持 jpg / png / webp");
        }

        ImageSanitizer.SanitizedImage image = ImageSanitizer.sanitize(file, format, maxBytes);

        LocalDate today = LocalDate.now();
        String relative = String.format("%04d/%02d/%s.%s",
                today.getYear(), today.getMonthValue(), UUID.randomUUID(), image.extension());
        Path base = Paths.get(properties.getUpload().getDir()).toAbsolutePath().normalize();
        Path target = base.resolve(relative).normalize();
        if (!target.startsWith(base)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "非法路径");
        }

        try {
            Files.createDirectories(target.getParent());
            Path temporary = Files.createTempFile(target.getParent(), ".upload-", ".tmp");
            try {
                Files.write(temporary, image.contents());
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE);
            } finally {
                Files.deleteIfExists(temporary);
            }
        } catch (IOException ex) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "写入文件失败");
        }

        String prefix = properties.getUpload().getPublicPrefix();
        return ApiResponse.ok(new UploadResult(prefix + "/" + relative));
    }

    public record UploadResult(String url) {
    }
}
