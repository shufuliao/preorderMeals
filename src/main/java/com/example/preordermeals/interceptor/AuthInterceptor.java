package com.example.preordermeals.interceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.net.http.HttpRequest;

@Component
public class AuthInterceptor implements HandlerInterceptor {
    private static final String ADMIN_TOKEN = "admin-secret";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String uri = request.getRequestURI();

        if (uri.startsWith("/admin")){
            String adminToken = request.getHeader("X-Admin-Token");
            if( adminToken == null || !adminToken.equals(ADMIN_TOKEN)){
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write("{\\\"error\\\": {\\\"code\\\": \\\"UNAUTHORIZED\\\", \\\"message\\\": \\\"管理員權限驗證失敗\\\", \\\"details\\\": {}}}");
                return  false;
            }
            return  true;
        } else if (uri.startsWith("/orders")) {
            String customerIdStr = request.getHeader("X-Customer-Id");

            if(customerIdStr == null || customerIdStr.isBlank()){
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write("{\\\"error\\\": {\\\"code\\\": \\\"UNAUTHORIZED\\\", \\\"message\\\": \\\"缺少 X-Customer-Id 身分識別\\\", \\\"details\\\": {}}}");
                return false;
            }

            try {
                Long customerId = Long.parseLong(customerIdStr);
                request.setAttribute("currentCustomerId", customerId);
            } catch (NumberFormatException n_e){
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write("{\\\"error\\\": {\\\"code\\\": \\\"UNAUTHORIZED\\\", \\\"message\\\": \\\"X-Customer-Id 格式錯誤\\\", \\\"details\\\": {}}}\"");
                return false;
            }
        }
        return true;
    }
}
