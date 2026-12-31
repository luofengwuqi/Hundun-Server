package com.hundun.server.auth;

import com.hundun.server.common.AppProperties;
import com.hundun.server.common.GlobalExceptionHandler;
import com.hundun.server.common.LanOriginResolver;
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
    private AppProperties props;

    @BeforeEach
    void setUp() {
        sso = mock(FileBrowserSsoService.class);
        target = mock(FileBrowserSsoTarget.class);
        when(target.browserOrigin()).thenReturn("https://files.hundun.fashion");
        when(target.isLanBrowserHost("192.168.0.119")).thenReturn(true);
        when(target.lanBrowserOrigin("http://192.168.0.119:5578")).thenReturn(java.net.URI.create("http://192.168.0.119:5579"));
        when(target.lanRedeemUrl("http://192.168.0.119:5578")).thenReturn(java.net.URI.create("http://192.168.0.119:5579/_hundun/sso"));
        when(sso.redeem(org.mockito.ArgumentMatchers.eq("code-123"), org.mockito.ArgumentMatchers.anyBoolean())).thenReturn("cookie-handle");
        when(sso.redeem("lan-code-123", true)).thenReturn("lan-cookie-handle");
        when(sso.authorize("lan-handle-1")).thenReturn(new FileBrowserSsoService.Credentials("hundun-1", "tok"));
        props = properties("https://hundun.fashion", "http://192.168.0.119:5578, http://192.168.0.120:5578/");
        props.getFileBrowserSso().setLanOrigins("http://192.168.0.119:5579,http://192.168.0.120:5579");
        controller = new FileBrowserSsoController(sso, target, new LanOriginResolver(props), props);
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
        AppProperties p = properties(origin, additionalOrigins);
        p.getFileBrowserSso().setLanOrigins("http://192.168.0.119:5579");
        return new FileBrowserSsoController(sso, target, new LanOriginResolver(p), p);
    }

    @Test
    void launchUsesLanRedeemUrlWhenFromLanOrigin() {
        var user = new com.hundun.server.common.CurrentUser.Context(1L, "tester", "t@e.com", null, List.of("ADMIN"));
        com.hundun.server.common.CurrentUser.set(user);
        when(sso.issue(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq("http://192.168.0.119:5578")))
                .thenReturn(new FileBrowserSsoService.Launch("http://192.168.0.119:5579/_hundun/sso", "c".repeat(43)));
        org.springframework.mock.web.MockHttpServletRequest request = new org.springframework.mock.web.MockHttpServletRequest();
        request.addHeader("Host", "192.168.0.119:5578");
        try {
            var result = controller.launch(request);
            org.junit.jupiter.api.Assertions.assertEquals("http://192.168.0.119:5579/_hundun/sso", result.data().action());
        } finally {
            com.hundun.server.common.CurrentUser.clear();
        }
    }

    @Test
    void lanRedeemSetsNonSecureLanCookieAndAuthorizesViaLanGatewayHeader() throws Exception {
        MockMvc mockMvc = mockMvc();
        mockMvc.perform(post("/api/file-browser-sso/redeem")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("code", "lan-code-123")
                        .header("Origin", "http://192.168.0.119:5578")
                        .header("X-Hundun-Lan-Gateway", "1")
                        .with(request -> {
                            request.setServerName("192.168.0.119");
                            return request;
                        }))
                .andExpect(status().isOk())
                .andExpect(header().string("Refresh", "0; url=/"))
                .andExpect(header().string("Set-Cookie", containsString("HUNDUN_FILES_LAN=lan-cookie-handle")))
                .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.not(containsString("Secure"))));

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/file-browser-sso/authorize")
                        .cookie(new jakarta.servlet.http.Cookie("HUNDUN_FILES_LAN", "lan-handle-1"))
                        .header("X-Hundun-Lan-Gateway", "1")
                        .with(request -> {
                            request.setServerName("192.168.0.119");
                            return request;
                        }))
                .andExpect(status().isNoContent());
        verify(sso).authorize("lan-handle-1");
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
