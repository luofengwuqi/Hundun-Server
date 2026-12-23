package com.hundun.server.appupdate.dto;

/**
 * 安卓端更新查询响应。notes 始终按纯文本返回，不渲染 HTML/Markdown。
 */
public record AppUpdateView(
        int versionCode,
        String versionName,
        int minSupportedVersionCode,
        String sha256,
        long sizeBytes,
        String apkUrl,
        String notes
) {
}
