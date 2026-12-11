package com.devteria.chat.service;

import com.devteria.chat.dto.request.ConversationRequest;
import com.devteria.chat.dto.response.ConversationResponse;
import com.devteria.chat.entity.Conversation;
import com.devteria.chat.entity.ParticipantInfo;
import com.devteria.chat.exception.AppException;
import com.devteria.chat.exception.ErrorCode;
import com.devteria.chat.mapper.ConversationMapper;
import com.devteria.chat.repository.ConversationRepository;
import com.devteria.chat.repository.httpclient.ProfileClient;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.StringJoiner;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ConversationService {
    ConversationRepository conversationRepository; // Truy vấn và lưu cuộc trò chuyện.
    ProfileClient profileClient; // Gọi Profile Service lấy thông tin người dùng.

    ConversationMapper conversationMapper; // Chuyển đổi Entity sang DTO.

    public List<ConversationResponse> myConversations() { // Lấy danh sách cuộc trò chuyện của người đang đăng nhập.
        String userId = SecurityContextHolder.getContext().getAuthentication().getName(); // Lấy userId từ thông tin xác thực.
        List<Conversation> conversations = conversationRepository.findAllByParticipantIdsContains(userId); // Tìm các cuộc trò chuyện có người dùng tham gia.

        return conversations.stream().map(this::toConversationResponse).toList(); // Chuyển danh sách Entity sang Response.
    }

    public ConversationResponse create(ConversationRequest request) { // Tạo cuộc trò chuyện hoặc trả về cuộc trò chuyện đã tồn tại.
        // Lấy thông tin người dùng

        String userId = SecurityContextHolder.getContext().getAuthentication().getName(); // Lấy ID người đang đăng nhập.

        // 2 cai nay tra ve ApiResponse
        var userInfoResponse = profileClient.getProfile(userId); // Lấy thông tin người đang đăng nhập.
        var participantInfoResponse = profileClient.getProfile(request.getParticipantIds().getFirst()); // Lấy thông tin người muốn nhắn tin cùng.

        // Xây dựng thông tin cuộc trò chuyện
        if (Objects.isNull(userInfoResponse) || Objects.isNull(participantInfoResponse)) { // Kiểm tra phản hồi từ Profile Service có null không.
            throw new AppException(ErrorCode.UNCATEGORIZED_EXCEPTION); // Ném lỗi nếu phản hồi không hợp lệ.
        }
        var userInfo = userInfoResponse.getResult(); // Lấy dữ liệu người đang đăng nhập.
        var participantInfo = participantInfoResponse.getResult(); // Lấy dữ liệu người muốn nhắn tin cùng.

        List<String> userIds = new ArrayList<>(); // Tạo danh sách ID người tham gia.
        userIds.add(userId); // Thêm ID người đang đăng nhập.
        userIds.add(participantInfo.getUserId()); // Thêm ID người muốn nhắn tin cùng.

        var sortedIds = userIds.stream().sorted().toList(); // Sắp xếp ID để A_B và B_A không tạo hai cuộc trò chuyện khác nhau.
        String userIdHash = generateParticipantHash(sortedIds); // Ghép các ID thành mã nhận diện nhóm người tham gia.

        var conversation = conversationRepository.findByParticipantsHash(userIdHash).orElseGet(() -> { // Tìm cuộc trò chuyện cũ, nếu chưa có thì tạo mới.
            List<ParticipantInfo> participantInfos = List.of( // Tạo danh sách thông tin hai người tham gia.
                    ParticipantInfo.builder() // Xây dựng thông tin người đang đăng nhập.
                            .userId(userInfo.getUserId()) // ID người dùng.
                            .username(userInfo.getUsername()) // Tên đăng nhập.
                            .firstName(userInfo.getFirstName()) // Tên.
                            .lastName(userInfo.getLastName()) // Họ.
                            .avatar(userInfo.getAvatar()) // Ảnh đại diện.
                            .build(),
                    ParticipantInfo.builder() // Xây dựng thông tin người còn lại.
                            .userId(participantInfo.getUserId())
                            .username(participantInfo.getUsername())
                            .firstName(participantInfo.getFirstName())
                            .lastName(participantInfo.getLastName())
                            .avatar(participantInfo.getAvatar())
                            .build()
            );

            Conversation newConversation = Conversation.builder() // Khởi tạo cuộc trò chuyện mới.
                    .type(request.getType()) // Loại cuộc trò chuyện (DIRECT hoặc GROUP).
                    .participantsHash(userIdHash) // Mã nhận diện nhóm người tham gia, tránh tạo trùng.
                    .createdDate(Instant.now()) // Thời điểm tạo.
                    .modifiedDate(Instant.now()) // Thời điểm cập nhật gần nhất.
                    .participants(participantInfos) // Danh sách người tham gia.
                    .build();

            return conversationRepository.save(newConversation); // Lưu cuộc trò chuyện mới vào MongoDB.
        });

        return toConversationResponse(conversation); // Chuyển cuộc trò chuyện sang Response và trả về.
    }

    private String generateParticipantHash(List<String> ids) { // Tạo chuỗi nhận diện từ danh sách ID.
        StringJoiner stringJoiner = new StringJoiner("_"); // Sử dụng dấu "_" để ngăn cách các ID.
        ids.forEach(stringJoiner::add); // Thêm lần lượt từng ID vào chuỗi.
        return stringJoiner.toString(); // Trả về chuỗi đã ghép, ví dụ: userA_userB.
    }

    private ConversationResponse toConversationResponse(Conversation conversation) { // Chuyển Entity sang Response và bổ sung thông tin hiển thị.
        String currentUserId = SecurityContextHolder.getContext().getAuthentication().getName(); // Lấy ID người đang đăng nhập.

        ConversationResponse conversationResponse = conversationMapper.toConversationResponse(conversation); // Mapping dữ liệu từ Entity sang DTO.

        conversation.getParticipants().stream() // Duyệt danh sách người tham gia.
                .filter(participantInfo -> !participantInfo.getUserId().equals(currentUserId)) // Loại bỏ chính người đang đăng nhập.
                .findFirst().ifPresent(participantInfo -> { // Lấy người còn lại đầu tiên nếu tồn tại.
                    conversationResponse.setConversationName(participantInfo.getUsername()); // Dùng username người còn lại làm tên cuộc trò chuyện.
                    conversationResponse.setConversationAvatar(participantInfo.getAvatar()); // Dùng avatar người còn lại làm ảnh cuộc trò chuyện.
                });

        return conversationResponse; // Trả về thông tin cuộc trò chuyện cho FE.
    }
}