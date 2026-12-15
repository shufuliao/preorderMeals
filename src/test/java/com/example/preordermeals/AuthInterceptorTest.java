package com.example.preordermeals;

import com.example.preordermeals.interceptor.AuthInterceptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

class AuthInterceptorTest {
    private AuthInterceptor interceptor;
    private MockHttpServletRequest request;
    private MockHttpServletResponse response;

    @BeforeEach
    void setUp(){
        interceptor = new AuthInterceptor();
        ReflectionTestUtils.setField(interceptor, "expectedAdminToken", "admin-secret");
        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();
    }

    @Test
    void ordersWithoutCustomerId_shouldReturn401() throws Exception{
        request.setRequestURI("/orders");

        boolean alllowed = interceptor.preHandle(request, response, new Object());

        assertFalse(alllowed);
        assertEquals(401, response.getStatus());
        assertTrue(response.getContentAsString().contains("UNAUTHORIZED"));
    }

    @Test
    void ordersWithInvalidCustomerId_shouldReturn401() throws Exception {
        request.setRequestURI("/orders");
        request.addHeader("X-Customer-Id", "abc");

        boolean allowed = interceptor.preHandle(request, response, new Object());

        assertFalse(allowed);
        assertEquals(401, response.getStatus());
        assertTrue(response.getContentAsString().contains("UNAUTHORIZED"));
    }

    @Test
    void ordersWithValidTrimmedCustomerId_shouldSetAttributeAndPass() throws Exception {
        request.setRequestURI("/orders/123");
        request.addHeader("X-Customer-Id", "  42  ");

        boolean allowed = interceptor.preHandle(request, response, new Object());

        assertTrue(allowed);
        assertEquals(42L, request.getAttribute("currentCustomerId"));
    }

    @Test
    void adminEndpointWithWrongToken_shouldReturn401() throws Exception {
        request.setRequestURI("/admin/orders");
        request.addHeader("X-Admin-Token", "wrong-token");

        boolean allowed = interceptor.preHandle(request, response, new Object());

        assertFalse(allowed);
        assertEquals(401, response.getStatus());
        assertTrue(response.getContentAsString().contains("UNAUTHORIZED"));
    }

    @Test
    void adminEndpointWithValidToken_shouldPass() throws Exception {
        request.setRequestURI("/admin/orders");
        request.addHeader("X-Admin-Token", "admin-secret");

        boolean allowed = interceptor.preHandle(request, response, new Object());

        assertTrue(allowed);
    }
}
