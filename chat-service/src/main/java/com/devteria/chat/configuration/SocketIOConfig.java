package com.devteria.chat.configuration;

import com.corundumstudio.socketio.SocketIOServer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// Mục đích: Tạo và cấu hình Socket.IO Server để FE và BE có thể trao đổi dữ liệu hai chiều theo thời gian thực.
// Giúp BE chủ động gửi tin nhắn mới xuống FE mà không cần FE liên tục gọi REST API để kiểm tra.
@Configuration // Đánh dấu đây là class cấu hình của Spring Boot.
public class SocketIOConfig {
    @Bean // Đăng ký SocketIOServer vào Spring Container để các class khác có thể inject và sử dụng.
    public SocketIOServer socketIOServer() {
        com.corundumstudio.socketio.Configuration config = new com.corundumstudio.socketio.Configuration(); // Tạo đối tượng chứa các thông số cấu hình cho Socket.IO Server.
        config.setPort(8099); // Thiết lập cổng 8099 dành riêng cho kết nối real-time giữa FE và BE.
        config.setOrigin("*"); // Cho phép FE từ mọi Origin kết nối tới Socket.IO Server.

        return new SocketIOServer(config); // Khởi tạo Socket.IO Server theo cấu hình trên, chưa thực sự khởi động Server.
    }
}