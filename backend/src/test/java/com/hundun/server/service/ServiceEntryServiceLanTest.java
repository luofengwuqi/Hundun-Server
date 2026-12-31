package com.hundun.server.service;

import com.hundun.server.auth.FileBrowserSsoTarget;
import com.hundun.server.auth.MagpieSsoService;
import com.hundun.server.common.AppProperties;
import com.hundun.server.common.CurrentUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ServiceEntryServiceLanTest {

    private ServiceCatalogService catalog;
    private ServiceEntryService service;
    private CurrentUser.Context user;

    @BeforeEach
    void setUp() {
        catalog = mock(ServiceCatalogService.class);
        AppProperties props = new AppProperties();
        props.setOrigin("https://hundun.fashion");
        props.getFileBrowserSso().setOrigin("https://files.hundun.fashion");
        props.getFileBrowserSso().setUpstream("http://127.0.0.1:8090");
        props.getFileBrowserSso().setLanOrigins("http://192.168.0.119:5579,http://192.168.0.120:5579");
        props.getMagpieSso().setOrigin("https://magpie.hundun.fashion");
        MagpieSsoService magpie = new MagpieSsoService(null, null, null, null, null, props);
        service = new ServiceEntryService(catalog, new FileBrowserSsoTarget(props), magpie);
        user = new CurrentUser.Context(1L, "tester", "tester@example.com", null, List.of("ADMIN"));
    }

    @Test
    void fileBrowserLanEntryKeepsSsoFlagAndUsesLanUrl() {
        Service s = external("F2", "https://files.hundun.fashion/", "http://192.168.0.119:5579/");
        when(catalog.requireVisibleService("F2", user)).thenReturn(s);

        var pub = service.entry("F2", user, null);
        assertEquals("https://files.hundun.fashion/", pub.url());
        assertTrue(pub.fileBrowserSso());
        assertFalse(pub.lanMode());

        var lan = service.entry("F2", user, "http://192.168.0.119:5578");
        assertEquals("http://192.168.0.119:5579/", lan.url());
        assertTrue(lan.fileBrowserSso());
        assertTrue(lan.lanMode());
    }

    @Test
    void magpieLanEntryUsesLanUrlWithoutPublicSso() {
        Service s = external("A7", "https://magpie.hundun.fashion/", "http://192.168.0.119:3426/?k=abc");
        when(catalog.requireVisibleService("A7", user)).thenReturn(s);

        var pub = service.entry("A7", user, null);
        assertTrue(pub.magpieSso());
        assertFalse(pub.lanMode());

        var lan = service.entry("A7", user, "http://192.168.0.119:5578");
        assertEquals("http://192.168.0.119:3426/?k=abc", lan.url());
        assertTrue(lan.lanMode());
        assertFalse(lan.magpieSso());
    }

    @Test
    void internalServiceIgnoresLanUrl() {
        Service s = new Service();
        s.setCode("A2");
        s.setCategory("A");
        s.setEntryType(ServiceEntryType.INTERNAL);
        s.setUrl("/admin");
        s.setLanUrl("http://192.168.0.119:9999/");
        when(catalog.requireVisibleService("A2", user)).thenReturn(s);
        var entry = service.entry("A2", user, "http://192.168.0.119:5578");
        assertEquals("/admin", entry.url());
        assertFalse(entry.lanMode());
    }

    private static Service external(String code, String url, String lanUrl) {
        Service s = new Service();
        s.setCode(code);
        s.setCategory(code.substring(0, 1));
        s.setEntryType(ServiceEntryType.EXTERNAL);
        s.setUrl(url);
        s.setLanUrl(lanUrl);
        s.setStatus("online");
        return s;
    }
}
