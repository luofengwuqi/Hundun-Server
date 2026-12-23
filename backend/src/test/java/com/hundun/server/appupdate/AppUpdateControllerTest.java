package com.hundun.server.appupdate;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hundun.server.common.AppProperties;
import com.hundun.server.common.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AppUpdateControllerTest {

    @TempDir
    Path tempDir;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        AppProperties properties = new AppProperties();
        properties.getAndroidUpdate().setDir(tempDir.toString());
        AppUpdateService service = new AppUpdateService(properties, new ObjectMapper());
        AppUpdateController controller = new AppUpdateController(service);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void returnsNoUpdateWhenReleaseDirectoryIsEmpty() throws Exception {
        mockMvc.perform(get("/api/app/update"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.message").value("ok"))
                .andExpect(jsonPath("$.data").doesNotExist());
    }

    @Test
    void returnsReleaseAndDownloadsApk() throws Exception {
        byte[] apk = "apk-binary-content".getBytes(StandardCharsets.UTF_8);
        Files.write(tempDir.resolve("hundun-server-2.apk"), apk);
        writeManifest(2, "1.0.1", 1, sha256(apk), apk.length, "修复手机端返回与布局问题");

        mockMvc.perform(get("/api/app/update"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.versionCode").value(2))
                .andExpect(jsonPath("$.data.versionName").value("1.0.1"))
                .andExpect(jsonPath("$.data.minSupportedVersionCode").value(1))
                .andExpect(jsonPath("$.data.sha256").value(sha256(apk)))
                .andExpect(jsonPath("$.data.sizeBytes").value(apk.length))
                .andExpect(jsonPath("$.data.apkUrl").value("/api/app/download/2"))
                .andExpect(jsonPath("$.data.notes").value("修复手机端返回与布局问题"));

        mockMvc.perform(get("/api/app/download/2"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/vnd.android.package-archive"))
                .andExpect(header().string("Content-Length", String.valueOf(apk.length)))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"hundun-server-2.apk\""))
                .andExpect(content().bytes(apk));
    }

    @Test
    void returns503ForBrokenRelease() throws Exception {
        Files.writeString(tempDir.resolve("latest.json"), "{broken");

        mockMvc.perform(get("/api/app/update"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value(50300))
                .andExpect(jsonPath("$.message").value("更新服务暂不可用，请稍后再试。"))
                .andExpect(jsonPath("$.data").doesNotExist());
    }

    @Test
    void returns404ForMissingOrInvalidDownloadPath() throws Exception {
        mockMvc.perform(get("/api/app/download/9"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40400));

        for (String version : new String[]{"abc", "0", "02", "2147483648", "99999999999"}) {
            mockMvc.perform(get("/api/app/download/" + version))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value(40400));
        }
    }

    @Test
    void rejectsNonGetMethods() throws Exception {
        mockMvc.perform(post("/api/app/update"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value(405));

        mockMvc.perform(post("/api/app/download/2"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value(405));
    }

    private void writeManifest(int versionCode, String versionName, int minSupported,
                               String sha256, long sizeBytes, String notes) throws Exception {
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
        Files.writeString(tempDir.resolve("latest.json"), json, StandardCharsets.UTF_8);
    }

    private static String sha256(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }
}
