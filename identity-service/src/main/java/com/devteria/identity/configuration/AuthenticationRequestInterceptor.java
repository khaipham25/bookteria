package com.devteria.identity.configuration;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

// Tự động lấy JWT Token từ request gửi đến Identity Service và gắn vào request OpenFeign khi gọi sang Microservice khác (ví dụ Profile Service).
public class AuthenticationRequestInterceptor implements RequestInterceptor {

    @Override
    public void apply(RequestTemplate template) { // Được gọi trước khi OpenFeign gửi HTTP Request.
        ServletRequestAttributes servletRequestAttributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes(); // Lấy thông tin HTTP Request hiện tại.

        var authHeader = servletRequestAttributes.getRequest().getHeader("Authorization"); // Lấy JWT Token từ header Authorization.

        if (StringUtils.hasText(authHeader)) { // Kiểm tra header Authorization có dữ liệu hay không.
            template.header("Authorization", authHeader); // Gắn token vào request OpenFeign gửi sang service khác.
        }
    }
}