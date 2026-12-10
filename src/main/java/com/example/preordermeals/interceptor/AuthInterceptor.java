package com.example.preordermeals.interceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;

@Component
public class AuthInterceptor implements HandlerInterceptor {

    @Value("${app.admin-token:admin-secret}")
    private String expectedAdminToken;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String uri = request.getRequestURI();

        if (uri.startsWith("/admin")) {
            String adminToken = request.getHeader("X-Admin-Token");
            if (adminToken == null || !expectedAdminToken.equals(adminToken)) {
                writeUnauthorized(response, "管理員權限驗證失敗");
                return false;
            }
            return true;
        }

        if (uri.startsWith("/orders")) {
            String customerIdStr = request.getHeader("X-Customer-Id");

            if (customerIdStr == null || customerIdStr.isBlank()) {
                writeUnauthorized(response, "缺少 X-Customer-Id 身分識別");
                return false;
            }

            try {
                Long customerId = Long.parseLong(customerIdStr.trim());
                request.setAttribute("currentCustomerId", customerId);
            } catch (NumberFormatException ex) {
                writeUnauthorized(response, "X-Customer-Id 格式錯誤");
                return false;
            }
        }

        return true;
    }

    private void writeUnauthorized(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        String body = String.format(
                "{\"error\": {\"code\": \"UNAUTHORIZED\", \"message\": \"%s\", \"details\": {}}}",
                escapeJson(message)
        );
        response.getWriter().write(body);
    }

    private String escapeJson(String value) {
        if (value == null) {
            return "";
        }
        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"");
    }
}