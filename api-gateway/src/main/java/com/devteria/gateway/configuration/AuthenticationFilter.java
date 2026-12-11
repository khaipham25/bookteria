
// Đây là class AuthenticationFilter trong API Gateway, có nhiệm vụ lấy JWT Token từ request, gọi Identity Service để xác thực token, sau đó quyết định cho request đi tiếp hay trả về lỗi 401 Unauthorized.
package com.devteria.gateway.configuration;

import com.devteria.gateway.dto.ApiResponse;
import com.devteria.gateway.service.IdentityService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.netty.handler.codec.http.HttpResponseStatus;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.netty.http.server.HttpServerResponse;

import java.util.Arrays;
import java.util.List;

// Mục đích: Xác thực JWT thông qua Identity Service trước khi cho request đi đến Microservice.
@Component // Đăng ký AuthenticationFilter thành Bean để Spring quản lý.
@Slf4j // Tạo biến log để ghi nhật ký.
@RequiredArgsConstructor // Tự tạo constructor để inject các field final.
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true) // Các field mặc định là private final.
public class AuthenticationFilter implements GlobalFilter, Ordered { // GlobalFilter lọc request chung, Ordered quy định thứ tự chạy.
    IdentityService identityService; // Gọi Identity Service để kiểm tra JWT.
    ObjectMapper objectMapper; // Chuyển đối tượng Java thành JSON.

    @NonFinal
    private String[] publicEndpoints = {
            "/identity/auth/.*",
            "/identity/users/registration",
            "/notification/email/send",
            "/file/media/download/.*"
    };

    @Value("${app.api-prefix}")
    @NonFinal
    private String apiPrefix;

    @Override // Ghi đè phương thức của GlobalFilter.
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) { // Xử lý request đi qua Gateway.
        log.info("Enter authentication filter...."); // Ghi log khi request vào Filter.

        if (isPublicEndpoint(exchange.getRequest())){
            return chain.filter(exchange);
        }

        // Get token from authorization header
        List<String> authHeader = exchange.getRequest().getHeaders().get(HttpHeaders.AUTHORIZATION); // Lấy Authorization Header chứa JWT từ request.
        if (CollectionUtils.isEmpty(authHeader)) { // Kiểm tra Header có rỗng hoặc không tồn tại.
            return unauthenticated(exchange.getResponse()); // Nếu thiếu token thì trả về lỗi 401.
        }

        String authToken = authHeader.getFirst().replace("Bearer ", ""); // Lấy token và loại bỏ tiền tố "Bearer ".
        log.info("Authentication Token: {}", authToken); // In token ra Console (không nên làm trong môi trường thực tế).
        return identityService.introspect(authToken).flatMap(introspectResponse -> { // Gọi Identity Service xác thực token và xử lý kết quả bất đồng bộ.
            if (introspectResponse.getResult().isValid()) { // Nếu Identity Service xác nhận token hợp lệ.
                return chain.filter(exchange); // Cho request tiếp tục đến Filter tiếp theo hoặc Microservice.
            } else { // Nếu token không hợp lệ.
                return unauthenticated(exchange.getResponse()); // Trả về HTTP 401, không cho request đi tiếp.
            }
        }).onErrorResume(throwable -> unauthenticated(exchange.getResponse())); // Nếu quá trình xử lý phát sinh lỗi thì trả về 401.
        // Verify token
        // Delegate- chuyen tiep cho identity service
        //
        // Cho request đi tiếp
    }

    @Override // Ghi đè phương thức của Ordered.
    public int getOrder() { // Xác định thứ tự thực thi của AuthenticationFilter.
        // return -1 dùng để thiết lập độ ưu tiên thực thi của AuthenticationFilter trong Spring Cloud Gateway.
        return -1; // Chạy trước các Filter có giá trị order lớn hơn -1.
    }

    private boolean isPublicEndpoint(ServerHttpRequest request) {
        return Arrays.stream(publicEndpoints) // Chuyển mảng API công khai thành Stream.
                .anyMatch(s -> request.getURI().getPath().matches(apiPrefix + s)); // Kiểm tra URL request có khớp với API công khai nào không.
    }

    Mono<Void> unauthenticated(ServerHttpResponse response) { // Tạo HTTP Response khi xác thực thất bại.
        ApiResponse<?> apiResponse = ApiResponse.builder() // Tạo đối tượng phản hồi lỗi theo cấu trúc ApiResponse.
                .code(1401) // Mã lỗi nghiệp vụ 1401 do ứng dụng quy định.
                .message("Unauthenticated") // Thông báo chưa được xác thực.
                .build(); // Hoàn thành tạo đối tượng ApiResponse.

        String body = null; // Biến lưu nội dung JSON trả về Client.
        try { // Bắt đầu xử lý chuyển đối tượng thành JSON.
            body = objectMapper.writeValueAsString(apiResponse); // Chuyển ApiResponse thành chuỗi JSON.
        } catch (JsonProcessingException e) { // Bắt lỗi nếu chuyển đổi JSON thất bại.
            throw new RuntimeException(e); // Ném lỗi RuntimeException chứa nguyên nhân gốc.
        }
        response.setStatusCode(HttpStatus.UNAUTHORIZED); // Đặt HTTP Status là 401 Unauthorized.
        response.getHeaders().add(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE); // Khai báo dữ liệu trả về có định dạng JSON.

        return response.writeWith( // Ghi nội dung JSON vào HTTP Response.
                Mono.just(response.bufferFactory().wrap(body.getBytes()))); // Chuyển chuỗi JSON thành byte buffer để gửi về Client.
    }
}