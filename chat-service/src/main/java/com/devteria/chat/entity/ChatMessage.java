package com.devteria.chat.entity;

import lombok.*;
import lombok.experimental.FieldDefaults;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.MongoId;

import java.time.Instant;

@Setter
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "chat_message")
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ChatMessage {
    // Một Conversation có thể chứa nhiều ChatMessage
    @MongoId
    String id; // ID duy nhất của từng tin nhắn.

    @Indexed
    String conversationId; // ID cuộc trò chuyện mà tin nhắn này thuộc về.

    String message; // Nội dung tin nhắn.

    ParticipantInfo sender; // Thông tin người gửi tin nhắn (userId, username, avatar,...).

    @Indexed
    Instant createdDate; // Thời điểm tin nhắn được gửi.
}