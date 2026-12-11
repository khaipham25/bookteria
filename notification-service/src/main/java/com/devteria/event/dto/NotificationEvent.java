package com.devteria.event.dto;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class NotificationEvent {
    String channel; // Hình thức gửi thông báo: EMAIL, SMS,...
    String recipient; // Người nhận thông báo (email hoặc số điện thoại)
    String templateCode; // Mã mẫu nội dung thông báo có sẵn
    Map<String, Object> param; // Các dữ liệu truyền vào mẫu thông báo
    String subject; // Tiêu đề thông báo
    String body; // Nội dung thông báo
}
