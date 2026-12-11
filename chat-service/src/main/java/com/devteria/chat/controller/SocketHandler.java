package com.devteria.chat.controller;

import com.corundumstudio.socketio.SocketIOClient;
import com.corundumstudio.socketio.SocketIOServer;
import com.corundumstudio.socketio.annotation.OnConnect;
import com.corundumstudio.socketio.annotation.OnDisconnect;
import com.corundumstudio.socketio.annotation.OnEvent;
import com.devteria.chat.dto.request.IntrospectRequest;
import com.devteria.chat.entity.WebSocketSession;
import com.devteria.chat.service.IdentityService;
import com.devteria.chat.service.WebSocketSessionService;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;

// Mục đích: Khởi động, dừng Socket.IO Server và xử lý các sự kiện kết nối, ngắt kết nối của Client.
@Component // Đưa SocketHandler vào Spring Container để Spring quản lý.
@RequiredArgsConstructor // Tạo constructor để inject SocketIOServer.
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Slf4j // Tạo biến log để ghi nhật ký hoạt động.
public class SocketHandler {
    SocketIOServer socketIOServer; // Inject Socket.IO Server đã được tạo trong SocketIOConfig.
    IdentityService identityService;
    WebSocketSessionService webSocketSessionService;


    // 	Khi FE kết nối
    @OnConnect // Tự động gọi hàm này khi có Client kết nối tới Socket.IO Server.
    public void clientConnected(SocketIOClient socketIOClient) { // socketIOClient đại diện cho kết nối của Client với Server.
        // Get Token from request param
        String token = socketIOClient.getHandshakeData().getSingleUrlParam("token");

        // Verify token
        var introspectResponse = identityService.introspect(IntrospectRequest.builder()
                        .token(token)
                .build());

        // If token is invalid disconnect
        if (introspectResponse.isValid()) {
            log.info("client connected: {}", socketIOClient.getSessionId()); // In ID phiên kết nối của Client.
            // lưu lại webSocketSession
            WebSocketSession  webSocketSession = WebSocketSession.builder()
                    .socketSessionId(socketIOClient.getSessionId().toString())
                    .userId(introspectResponse.getUserId())
                    .createdAt(Instant.now())
                    .build();
            webSocketSession = webSocketSessionService.create(webSocketSession);

            log.info("WebSocketSession created: {}", webSocketSession.getId());
        } else {
            log.error("introspect failed: {}", socketIOClient.getSessionId());
            socketIOClient.disconnect();
        }

    }

    @OnDisconnect // Tự động gọi hàm này khi Client ngắt kết nối khỏi Server.
    public void clientDisconnected(SocketIOClient socketIOClient) {
        log.info("client disconnected: {}", socketIOClient.getSessionId()); // In ID phiên kết nối vừa bị ngắt.
        webSocketSessionService.deleteSession(socketIOClient.getSessionId().toString());
    }

    // @PostConstruct chạy trước, @OnConnect chạy sau khi có Client kết nối tới Socket.IO Server.
    @PostConstruct // Tự động chạy sau khi Spring khởi tạo Bean SocketHandler và inject dependency.
    public void startServer() {
        socketIOServer.start(); // Khởi động Socket.IO Server trên cổng 8099 đã cấu hình.
        socketIOServer.addListeners(this); // Đăng ký các hàm lắng nghe sự kiện trong class SocketHandler với Server.
        log.info("SocketIOServer started"); // Thông báo Server đã khởi động.
    }

    @PreDestroy // Tự động chạy trước khi Spring hủy Bean SocketHandler khi ứng dụng tắt bình thường.
    public void stopServer() {
        socketIOServer.stop(); // Dừng Socket.IO Server và giải phóng tài nguyên kết nối.
        log.info("SocketIOServer stopped");
    }
}