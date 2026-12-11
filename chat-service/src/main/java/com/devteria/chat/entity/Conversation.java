package com.devteria.chat.entity;

import lombok.*;
import lombok.experimental.FieldDefaults;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.MongoId;

import java.time.Instant;
import java.util.List;

@Setter
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "conversation")
@FieldDefaults(level = AccessLevel.PRIVATE)
public class Conversation {
    @MongoId // Đánh dấu thuộc tính id là khóa chính của document trong MongoDB.
    String id; // ID duy nhất của cuộc trò chuyện.

    String type; // Loại cuộc trò chuyện: GROUP (nhóm), DIRECT (1-1).

    @Indexed(unique = true) // Tạo index duy nhất, không cho phép participantsHash trùng lặp.
    String participantsHash; // Chuỗi định danh được tạo từ danh sách người tham gia, giúp tránh tạo trùng cuộc trò chuyện.
    // Ví dụ participantsHash: Người A và người B đã có cuộc trò chuyện riêng. Khi B muốn nhắn tin cho A, hệ thống có thể dựa vào participantsHash để tìm lại cuộc trò chuyện cũ thay vì tạo cuộc trò chuyện mới, nếu hash được tạo nhất quán từ ID của hai người.

    List<ParticipantInfo> participants; // Danh sách thông tin những người tham gia cuộc trò chuyện.

    Instant createdDate; // Thời điểm tạo cuộc trò chuyện.

    Instant modifiedDate; // Thời điểm cập nhật cuộc trò chuyện gần nhất.
}
