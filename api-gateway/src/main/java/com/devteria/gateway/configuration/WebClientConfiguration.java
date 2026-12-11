
package com.devteria.gateway.configuration;

import com.devteria.gateway.repository.IdentityClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsWebFilter;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.support.WebClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

import java.util.List;

@Configuration // Đánh dấu class chứa cấu hình Spring và các Bean.
public class WebClientConfiguration {

    // Gateway có thể gọi Identity Service để kiểm tra JWT Token mà không cần tự viết code gửi HTTP Request thủ công.
    // Đúng rồi! WebClient + HttpServiceProxyFactory có chức năng gần giống OpenFeign.
    // Cả hai đều giúp Microservice này gọi API của Microservice khác.
    @Bean // Đăng ký WebClient thành Bean để Spring quản lý.
    WebClient webClient() {
        return WebClient.builder() // Tạo WebClient dùng để gọi HTTP API.
                .baseUrl("http://localhost:8080/identity") // Địa chỉ mặc định của Identity Service.
                .build(); // Hoàn thành việc tạo WebClient.
    }


    @Bean // Đăng ký CorsWebFilter thành Bean để Spring quản lý.
    CorsWebFilter corsWebFilter(){ // Tạo bộ lọc xử lý CORS cho API Gateway.
        CorsConfiguration corsConfiguration = new CorsConfiguration(); // Tạo đối tượng cấu hình CORS.
        corsConfiguration.setAllowedOrigins(List.of("*")); // Cho phép tất cả origin gọi API.
        corsConfiguration.setAllowedHeaders(List.of("*")); // Cho phép tất cả HTTP Request Header.
        corsConfiguration.setAllowedMethods(List.of("*")); // Cho phép tất cả HTTP Method như GET, POST, PUT, DELETE.

        UrlBasedCorsConfigurationSource urlBasedCorsConfigurationSource = new UrlBasedCorsConfigurationSource(); // Tạo nơi lưu cấu hình CORS theo đường dẫn URL.
        urlBasedCorsConfigurationSource.registerCorsConfiguration("/**", corsConfiguration); // Áp dụng cấu hình CORS cho tất cả đường dẫn API.

        return new CorsWebFilter(urlBasedCorsConfigurationSource); // Tạo bộ lọc CORS sử dụng cấu hình trên.
    }


    @Bean // Đăng ký IdentityClient thành Bean để có thể inject vào class khác.
    IdentityClient identityClient(WebClient webClient) { // Nhận WebClient đã được Spring tạo.
        HttpServiceProxyFactory httpServiceProxyFactory = HttpServiceProxyFactory
                .builderFor(WebClientAdapter.create(webClient)).build(); // Tạo Factory giúp gọi API thông qua WebClient.

        return httpServiceProxyFactory.createClient(IdentityClient.class); // Tạo đối tượng triển khai IdentityClient để gọi API Identity Service.
    }
}
