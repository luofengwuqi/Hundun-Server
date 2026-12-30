package com.hundun.server.auth;

import com.hundun.server.common.AppProperties;
import com.hundun.server.common.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class FileBrowserSsoControllerTest {

    private FileBrowserSsoService sso;
    private FileBrowserSsoTarget target;
    private FileBrowserSsoController controller;

    @BeforeEach
    void setUp() {
        sso = mock(FileBrowserSsoService.class);
        target = mock(FileBrowserSsoTarget.class);
        when(target.browserOrigin()).thenReturn("https://files.hundun.fashion");
        when(sso.redeem("code-123")).thenReturn("cookie-handle");
        controller = new FileBrowserSsoController(sso, target, properties(
                "https://hundun.fashion",
                "http://192.168.0.119:5578, http://192.168.0.120:5578/"));
    }

    @Test
    void redeemRedirectsMainOriginAndRefreshesConfiguredOrigins() throws Exception {
        MockMvc mockMvc = mockMvc();
        mockMvc.perform(post("/api/file-browser-sso/redeem")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("code", "code-123")
                        .header("Origin", "https://hundun.fashion")
                        .with(request -> {
                            request.setServerName("files.hundun.fashion");
                            return request;
                        }))
                .andExpect(status().isSeeOther())
                .andExpect(header().string("Location", "/"))
                .andExpect(header().string("Set-Cookie",
                        containsString("__Host-HUNDUN_FILES=cookie-handle")));

        for (String origin : List.of("http://192.168.0.119:5578", "http://192.168.0.120:5578")) {
            mockMvc.perform(post("/api/file-browser-sso/redeem")
                            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                            .param("code", "code-123")
                            .header("Origin", origin)
                            .with(request -> {
                                request.setServerName("files.hundun.fashion");
                                return request;
                            }))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Content-Type", "text/html"))
                    .andExpect(header().string("Refresh", "0; url=/"))
                    .andExpect(header().doesNotExist("Location"))
                    .andExpect(header().string("Set-Cookie",
                            containsString("__Host-HUNDUN_FILES=cookie-handle")))
                    .andExpect(header().string("Set-Cookie", containsString("Secure")))
                    .andExpect(header().string("Set-Cookie", containsString("HttpOnly")))
                    .andExpect(header().string("Set-Cookie", containsString("SameSite=Strict")));
        }
    }

    @Test
    void redeemRejectsUnknownOrMissingOrigin() throws Exception {
        MockMvc mockMvc = mockMvc();
        for (String origin : List.of("http://192.168.0.121:5578", "https://evil.example",
                "http://192.168.0.119:5578/")) {
            mockMvc.perform(post("/api/file-browser-sso/redeem")
                            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                            .param("code", "code-123")
                            .header("Origin", origin)
                            .with(request -> {
                                request.setServerName("files.hundun.fashion");
                                return request;
                            }))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(40300));
        }

        mockMvc.perform(post("/api/file-browser-sso/redeem")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("code", "code-123")
                        .with(request -> {
                            request.setServerName("files.hundun.fashion");
                            return request;
                        }))
                .andExpect(status().isForbidden());
        verify(sso, never()).redeem(anyString());
    }

    @Test
    void redeemRejectsQueryStringAndWrongHost() throws Exception {
        MockMvc mockMvc = mockMvc();
        mockMvc.perform(post("/api/file-browser-sso/redeem")
                        .queryParam("next", "/")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("code", "code-123")
                        .header("Origin", "http://192.168.0.119:5578")
                        .with(request -> {
                            request.setServerName("files.hundun.fashion");
                            return request;
                        }))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/file-browser-sso/redeem")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("code", "code-123")
                        .header("Origin", "http://192.168.0.119:5578")
                        .with(request -> {
                            request.setServerName("hundun.fashion");
                            return request;
                        }))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40400));
        verify(sso, never()).redeem(anyString());
    }

    @Test
    void normalizesTrailingSlashAndDefaultPort() throws Exception {
        FileBrowserSsoController normalized = controllerFor("https://hundun.fashion:443/",
                "http://192.168.0.119:5578/");
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(normalized)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        mockMvc.perform(post("/api/file-browser-sso/redeem")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("code", "code-123")
                        .header("Origin", "https://hundun.fashion")
                        .with(request -> {
                            request.setServerName("files.hundun.fashion");
                            return request;
                        }))
                .andExpect(status().isSeeOther());
    }

    @Test
    void rejectsMalformedOriginsAtStartup() {
        assertThrows(IllegalArgumentException.class, () -> controllerFor(
                "https://hundun.fashion", "http://192.168.0.119:5578/path"));
        assertThrows(IllegalArgumentException.class, () -> controllerFor(
                "https://hundun.fashion", "ftp://192.168.0.119:5578"));
        assertThrows(IllegalArgumentException.class, () -> controllerFor(
                "https://hundun.fashion", "http://user@192.168.0.119:5578"));
        assertThrows(IllegalArgumentException.class, () -> controllerFor("not-a-url", ""));
    }

    private FileBrowserSsoController controllerFor(String origin, String additionalOrigins) {
        return new FileBrowserSsoController(sso, target, properties(origin, additionalOrigins));
    }

    private MockMvc mockMvc() {
        return MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private static AppProperties properties(String origin, String additionalOrigins) {
        AppProperties properties = new AppProperties();
        properties.setOrigin(origin);
        properties.setAdditionalOrigins(additionalOrigins);
        return properties;
    }
}
