package com.hundun.server.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hundun.server.user.IdentityMapper;
import com.hundun.server.user.UserMapper;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class AuthFilterPublicPathsTest {

    @Test
    void onlyAllowsExactGetForPublicAppEndpoints() {
        assertTrue(AuthFilter.isPublicAppRead("GET", "/api/app/update"));
        assertTrue(AuthFilter.isPublicAppRead("GET", "/api/app/download/2"));
        assertTrue(AuthFilter.isPublicAppRead("GET", "/api/app/download/2147483647"));

        assertFalse(AuthFilter.isPublicAppRead("POST", "/api/app/update"));
        assertFalse(AuthFilter.isPublicAppRead("HEAD", "/api/app/update"));
        assertFalse(AuthFilter.isPublicAppRead("GET", "/api/app/update/"));
        assertFalse(AuthFilter.isPublicAppRead("GET", "/api/app/download"));
        assertFalse(AuthFilter.isPublicAppRead("GET", "/api/app/download/"));
        assertFalse(AuthFilter.isPublicAppRead("GET", "/api/app/download/0"));
        assertFalse(AuthFilter.isPublicAppRead("GET", "/api/app/download/02"));
        assertFalse(AuthFilter.isPublicAppRead("GET", "/api/app/download/-1"));
        assertFalse(AuthFilter.isPublicAppRead("GET", "/api/app/download/abc"));
        assertFalse(AuthFilter.isPublicAppRead("GET", "/api/app/download/2147483648"));
        assertFalse(AuthFilter.isPublicAppRead("GET", "/api/app/download/2/extra"));
        assertFalse(AuthFilter.isPublicAppRead("GET", "/api/app/download/../latest.json"));
        assertFalse(AuthFilter.isPublicAppRead("GET", "/api/app/private"));
        assertFalse(AuthFilter.isPublicAppRead("POST", "/api/app/download/2"));
    }

    @Test
    void filterAllowsPublicGetRequestsWithoutSessionLookup() throws Exception {
        AuthFilter filter = newFilter();
        MockFilterChain chain = new MockFilterChain();
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/app/download/12");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        assertNotNull(chain.getRequest());
        assertEquals(200, response.getStatus());
    }

    @Test
    void filterRejectsNonGetAndMalformedPublicPaths() throws Exception {
        AuthFilter filter = newFilter();

        assertRejected(filter, "POST", "/api/app/update");
        assertRejected(filter, "POST", "/api/app/download/2");
        assertRejected(filter, "GET", "/api/app/download/abc");
        assertRejected(filter, "GET", "/api/app/private");
    }

    @Test
    void filterAllowsExactUpdateGetWithoutSessionLookup() throws Exception {
        AuthFilter filter = newFilter();
        MockFilterChain chain = new MockFilterChain();
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/app/update");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        assertNotNull(chain.getRequest());
        assertEquals(200, response.getStatus());
    }

    @Test
    void onlyAllowsExactActivationAndHealthRequests() throws Exception {
        AuthFilter filter = newFilter();
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(new MockHttpServletRequest("POST", "/api/v1/activate"),
                new MockHttpServletResponse(), chain);
        assertNotNull(chain.getRequest());

        assertTrue(AuthFilter.isPublicLicenseRequest("GET", "/api/v1/health"));
        assertRejected(filter, "GET", "/api/v1/activate");
        assertRejected(filter, "POST", "/api/v1/activate/");
        assertRejected(filter, "POST", "/api/v1/health");
        assertRejected(filter, "POST", "/api/admin/software-activation-codes");
    }

    private static void assertRejected(AuthFilter filter, String method, String path) throws Exception {
        MockFilterChain chain = new MockFilterChain();
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        assertNull(chain.getRequest());
        assertEquals(401, response.getStatus());
        assertTrue(response.getContentAsString().contains("\"code\":40100"));
    }

    private static AuthFilter newFilter() {
        return new AuthFilter(
                mock(SessionService.class),
                mock(UserMapper.class),
                mock(IdentityMapper.class),
                new ObjectMapper()
        );
    }
}
