package com.devteria.chat.repository;

import com.devteria.chat.entity.Conversation;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ConversationRepository extends MongoRepository<Conversation, String> {

    Optional<Conversation> findByParticipantsHash(String hash); // Tìm cuộc trò chuyện theo hash để tránh tạo trùng.

    @Query("{'participants.userId' : ?0}") // Tìm các cuộc trò chuyện có userId nằm trong danh sách participants.
    List<Conversation> findAllByParticipantIdsContains(String userId); // Lấy tất cả cuộc trò chuyện mà người dùng tham gia.
}
