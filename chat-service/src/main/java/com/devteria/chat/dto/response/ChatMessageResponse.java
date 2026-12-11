package com.devteria.chat.dto.response;

import com.devteria.chat.entity.ParticipantInfo;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.Instant;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ChatMessageResponse {
    String id; // ID duy nhất của tin nhắn.
    String conversationId; // ID cuộc trò chuyện chứa tin nhắn này.
    boolean me; // Xác định tin nhắn có phải do người đang đăng nhập gửi hay không (true: của mình, false: của người khác).
    String message; // Nội dung tin nhắn.
    ParticipantInfo sender; // Thông tin người gửi như userId, username, avatar.
    Instant createdDate; // Thời điểm tin nhắn được gửi.
}
