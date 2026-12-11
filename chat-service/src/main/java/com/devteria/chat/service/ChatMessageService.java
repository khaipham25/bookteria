package com.devteria.chat.service;

import com.corundumstudio.socketio.SocketIOServer;
import com.devteria.chat.dto.request.ChatMessageRequest;
import com.devteria.chat.dto.response.ChatMessageResponse;
import com.devteria.chat.dto.response.UserProfileResponse;
import com.devteria.chat.entity.ChatMessage;
import com.devteria.chat.entity.ParticipantInfo;
import com.devteria.chat.entity.WebSocketSession;
import com.devteria.chat.exception.AppException;
import com.devteria.chat.exception.ErrorCode;
import com.devteria.chat.mapper.ChatMessageMapper;
import com.devteria.chat.repository.ChatMessageRepository;
import com.devteria.chat.repository.ConversationRepository;
import com.devteria.chat.repository.WebSocketSessionRepository;
import com.devteria.chat.repository.httpclient.ProfileClient;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ChatMessageService {
    SocketIOServer socketIOServer; // Quản lý kết nối Socket.IO và gửi tin nhắn realtime đến FE.
    ChatMessageRepository chatMessageRepository; // Truy vấn và lưu trữ tin nhắn trong MongoDB.
    ConversationRepository conversationRepository; // Truy vấn cuộc hội thoại và danh sách thành viên.
    WebSocketSessionRepository webSocketSessionRepository; // Truy vấn thông tin kết nối Socket.IO của người dùng.
    ProfileClient profileClient; // Gọi API sang Profile Service để lấy thông tin người dùng.

    ObjectMapper objectMapper; // Chuyển đối tượng Java thành JSON để gửi qua Socket.IO.
    ChatMessageMapper chatMessageMapper; // Chuyển đổi dữ liệu giữa Request, Entity và Response.

    public List<ChatMessageResponse> getMessages(String conversationId) { // Lấy lịch sử tin nhắn khi người dùng mở một cuộc hội thoại.
        // Lấy userId để kiểm tra quyền truy cập cuộc hội thoại và xác định tin nhắn nào là của mình.
        String userId = SecurityContextHolder.getContext().getAuthentication().getName(); // Lấy ID người đang đăng nhập từ token.

        // Đảm bảo người dùng chỉ được xem tin nhắn của cuộc hội thoại mà mình tham gia, tránh đọc trộm tin nhắn bằng cách truyền conversationId của người khác.
        conversationRepository.findById(conversationId).orElseThrow(() -> new AppException(ErrorCode.CONVERSATION_NOT_FOUND)) // Tìm cuộc hội thoại theo ID, không tồn tại thì báo lỗi.
                .getParticipants() // Lấy danh sách thành viên thuộc cuộc hội thoại.
                .stream() // Duyệt danh sách thành viên để kiểm tra quyền truy cập.
                .filter(participantInfo -> userId.equals(participantInfo.getUserId())) // Lọc thành viên có ID trùng với người đang đăng nhập.
                .findAny().orElseThrow(() -> new AppException(ErrorCode.CONVERSATION_NOT_FOUND)); // Báo lỗi nếu người đang đăng nhập không thuộc cuộc hội thoại.

        var messages = chatMessageRepository.findAllByConversationIdOrderByCreatedDateDesc(conversationId); // Lấy tất cả tin nhắn thuộc cuộc hội thoại, sắp xếp từ mới nhất đến cũ nhất.

        return messages.stream().map(this::toChatMessageResponse).toList(); // Chuyển từng tin nhắn thành Response và xác định me để FE hiển thị đúng bên trái hoặc bên phải.
    }

    public ChatMessageResponse create(ChatMessageRequest request) throws JsonProcessingException { // Tạo, lưu và gửi tin nhắn realtime đến các thành viên cuộc hội thoại.
        String userId = SecurityContextHolder.getContext().getAuthentication().getName(); // Lấy ID người gửi từ token để xác định chính xác ai đang gửi tin nhắn.

        // Kiểm tra cuộc hội thoại tồn tại và người gửi có quyền nhắn tin, tránh gửi tin nhắn vào cuộc hội thoại của người khác.
        var conversation = conversationRepository.findById(request.getConversationId()).orElseThrow(() -> new AppException(ErrorCode.CONVERSATION_NOT_FOUND)); // Tìm cuộc hội thoại cần gửi tin nhắn theo conversationId từ request.

        conversation.getParticipants() // Lấy danh sách thành viên thuộc cuộc hội thoại.
                .stream() // Duyệt danh sách thành viên để kiểm tra quyền gửi tin nhắn.
                .filter(participantInfo -> userId.equals(participantInfo.getUserId())) // Lọc thành viên có ID trùng với ID người gửi.
                .findAny().orElseThrow(() -> new AppException(ErrorCode.CONVERSATION_NOT_FOUND)); // Báo lỗi nếu người gửi không thuộc cuộc hội thoại.

        // Lấy thông tin người gửi từ Profile Service để lưu kèm tin nhắn và hiển thị tên, avatar trên FE.
        var userResponse = profileClient.getProfile(userId); // Gọi API của Profile Service để lấy thông tin người gửi theo userId.
        if (Objects.isNull(userResponse)) { // Kiểm tra phản hồi từ Profile Service có null không.
            throw new AppException(ErrorCode.UNCATEGORIZED_EXCEPTION); // Báo lỗi nếu không nhận được phản hồi từ Profile Service.
        }
        UserProfileResponse userInfo = userResponse.getResult(); // Lấy thông tin cá nhân của người gửi từ Response.

        // Xây dựng tin nhắn đầy đủ nội dung, thông tin người gửi và thời gian gửi trước khi lưu vào database.
        ChatMessage chatMessage = chatMessageMapper.toChatMessage(request); // Chuyển nội dung tin nhắn và conversationId từ Request sang Entity ChatMessage.
        chatMessage.setSender(ParticipantInfo.builder() // Tạo và gán thông tin người gửi để biết tin nhắn này do ai gửi.
                .userId(userInfo.getUserId()) // ID người gửi, dùng để xác định tin nhắn có phải của mình không.
                .username(userInfo.getUsername()) // Tên đăng nhập của người gửi.
                .firstName(userInfo.getFirstName()) // Tên người gửi.
                .lastName(userInfo.getLastName()) // Họ người gửi.
                .avatar(userInfo.getAvatar()) // Ảnh đại diện người gửi để hiển thị trên FE.
                .build());
        chatMessage.setCreatedDate(Instant.now()); // Gán thời điểm gửi để hiển thị và sắp xếp tin nhắn theo thời gian.

        // Lưu tin nhắn để không bị mất khi người dùng tải lại trang, mất kết nối hoặc đang offline.
        chatMessage = chatMessageRepository.save(chatMessage); // Lưu tin nhắn vào MongoDB và nhận lại tin nhắn đã được lưu.

        // Mục đích: Gửi tin nhắn realtime đến các Client đang kết nối thuộc cuộc hội thoại mà không cần FE gọi lại API hoặc F5 trang.

        // Publish socket event to clients in conversation.
        // Xác định những người dùng và những kết nối Socket.IO nào cần nhận tin nhắn để tránh gửi nhầm cho người ngoài cuộc hội thoại.

        // Lấy danh sách userId của tất cả thành viên thuộc cuộc hội thoại, bao gồm cả người gửi, để tìm các kết nối cần nhận tin nhắn.
        List<String> userIds = conversation.getParticipants().stream().map(ParticipantInfo::getUserId).toList();

        // Lấy các WebSocketSession của thành viên để biết mỗi người đang kết nối bằng session nào, sau đó tạo Map để tra cứu nhanh và xác định me riêng cho từng Client.
        // xem ai đang đăng nhập
        Map<String, WebSocketSession> webSocketSessionIds = webSocketSessionRepository
                .findAllByUserIdIn(userIds).stream() // Lấy tất cả WebSocketSession có userId thuộc danh sách thành viên cuộc hội thoại.
                .collect(Collectors.toMap( // Chuyển danh sách WebSocketSession thành Map để tìm thông tin session nhanh theo socketSessionId.
                        WebSocketSession::getSocketSessionId, // Key: ID kết nối Socket.IO, dùng để đối chiếu với sessionId của Client.
                        Function.identity())); // Value: Chính đối tượng WebSocketSession để lấy userId của người sở hữu kết nối.

        ChatMessageResponse chatMessageResponse = chatMessageMapper.toChatMessageResponse(chatMessage); // Chuyển tin nhắn đã lưu thành Response để bổ sung me trước khi gửi qua Socket.IO.
        socketIOServer.getAllClients().forEach(client -> { // Duyệt tất cả Client đang kết nối với Socket.IO Server để tìm đúng Client cần nhận tin nhắn.
            // kidm tra xem có websocketsession cần gửi k
            var webSocketSession = webSocketSessionIds.get(client.getSessionId().toString()); // Dùng sessionId của Client để tìm thông tin kết nối và xác định Client thuộc người dùng nào.
            if (Objects.nonNull(webSocketSession)) { // Chỉ gửi tin nhắn nếu Client có session thuộc một thành viên trong cuộc hội thoại.
                String message = null; // Khai báo biến chứa dữ liệu tin nhắn dạng JSON để gửi xuống FE.
                try {
                    chatMessageResponse.setMe(webSocketSession.getUserId().equals(userInfo.getUserId())); // So sánh ID chủ session với ID người gửi: me = true thì FE hiện bên phải, me = false thì hiện bên trái.
                    message = objectMapper.writeValueAsString(chatMessageResponse); // Chuyển Response thành JSON sau khi xác định me riêng cho Client hiện tại.
                    client.sendEvent("message", message); // Gửi sự kiện "message" để FE nhận và cập nhật tin nhắn ngay lập tức mà không cần F5.

                } catch (JsonProcessingException e) { // Bắt lỗi khi chuyển ChatMessageResponse thành JSON.
                    throw new RuntimeException(e); // Chuyển thành unchecked exception vì lambda forEach không hỗ trợ ném checked exception này trực tiếp.
                }
            }
        });

        // Trả về kết quả tạo tin nhắn cho Client đã gọi HTTP API, độc lập với việc gửi tin nhắn qua Socket.IO.
        return toChatMessageResponse(chatMessage); // Chuyển tin nhắn đã lưu thành Response, xác định me của người gửi và trả về FE qua HTTP.
    }

    private ChatMessageResponse toChatMessageResponse(ChatMessage chatMessage) { // Dùng chung để chuyển Entity thành Response và xác định tin nhắn thuộc về người đang đăng nhập hay người khác.
        String userId = SecurityContextHolder.getContext().getAuthentication().getName(); // Lấy ID người đang đăng nhập để so sánh với ID người gửi tin nhắn.
        var chatMessageResponse = chatMessageMapper.toChatMessageResponse(chatMessage); // Chuyển Entity thành DTO để trả dữ liệu cần thiết về FE.

        // Xác định vị trí hiển thị tin nhắn trên FE: tin nhắn của mình nằm bên phải, tin nhắn của người khác nằm bên trái.
        chatMessageResponse.setMe(userId.equals(chatMessage.getSender().getUserId()));

        return chatMessageResponse; // Trả về Response đã xác định tin nhắn có phải của người đang đăng nhập không.
    }
}