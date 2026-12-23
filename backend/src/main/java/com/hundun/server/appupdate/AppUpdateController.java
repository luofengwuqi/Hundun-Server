package com.hundun.server.appupdate;

import com.hundun.server.appupdate.dto.AppUpdateView;
import com.hundun.server.common.ApiResponse;
import com.hundun.server.common.BusinessException;
import com.hundun.server.common.ErrorCode;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.regex.Pattern;

/**
 * 安卓端公开更新接口：只读、无用户数据、无目录列表。
 * 公开 GET 白名单在 AuthFilter 中精确控制。
 */
@RestController
@RequestMapping("/api/app")
public class AppUpdateController {

    private static final MediaType APK_MEDIA_TYPE = MediaType.parseMediaType("application/vnd.android.package-archive");
    private static final Pattern POSITIVE_VERSION = Pattern.compile("^[1-9][0-9]{0,9}$");

    private final AppUpdateService updateService;

    public AppUpdateController(AppUpdateService updateService) {
        this.updateService = updateService;
    }

    @GetMapping("/update")
    public ResponseEntity<ApiResponse<AppUpdateView>> latest() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.ok(updateService.latest()));
    }

    @GetMapping("/download/{versionCode}")
    public ResponseEntity<Resource> download(@PathVariable String versionCode) {
        Integer parsed = parseVersionCode(versionCode);
        if (parsed == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "更新包不存在。");
        }
        AppUpdateService.DownloadFile file = updateService.download(parsed);
        return ResponseEntity.ok()
                .contentType(APK_MEDIA_TYPE)
                .contentLength(file.sizeBytes())
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + file.fileName() + "\"")
                .cacheControl(CacheControl.noStore())
                .body(new FileSystemResource(file.path()));
    }

    private static Integer parseVersionCode(String value) {
        if (value == null || !POSITIVE_VERSION.matcher(value).matches()) {
            return null;
        }
        try {
            int parsed = Integer.parseInt(value);
            return parsed > 0 ? parsed : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
