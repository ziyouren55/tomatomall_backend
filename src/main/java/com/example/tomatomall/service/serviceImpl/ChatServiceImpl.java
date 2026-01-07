package com.example.tomatomall.service.serviceImpl;

import com.example.tomatomall.exception.TomatoMallException;
import com.example.tomatomall.po.*;
import com.example.tomatomall.repository.*;
import com.example.tomatomall.service.ChatService;
import com.example.tomatomall.vo.PageResultVO;
import com.example.tomatomall.vo.chat.ChatMessageVO;
import com.example.tomatomall.vo.chat.ChatSessionVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class ChatServiceImpl implements ChatService {

    @Autowired
    private ChatSessionRepository chatSessionRepository;

    @Autowired
    private ChatMessageRepository chatMessageRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private StoreRepository storeRepository;

    @Autowired
    private SimpMessagingTemplate simpMessagingTemplate;

    @Override
    public List<ChatSessionVO> getUserChatSessions(Integer userId) {
        List<ChatSession> sessions = chatSessionRepository.findActiveSessionsByUserId(userId);
        return sessions.stream().map(this::convertToSessionVO).collect(Collectors.toList());
    }

    @Override
    public ChatSessionVO getChatSession(Integer sessionId, Integer userId) {
        Optional<ChatSession> sessionOpt = chatSessionRepository.findById(sessionId);
        if (sessionOpt.isEmpty()) {
            throw TomatoMallException.chatSessionNotFound();
        }

        ChatSession session = sessionOpt.get();
        if (!session.getUser1Id().equals(userId) && !session.getUser2Id().equals(userId)) {
            throw TomatoMallException.permissionDenied();
        }

        return convertToSessionVO(session);
    }

    @Override
    @Transactional
    public ChatSession createOrGetSession(Integer customerId, Integer storeId) {
        // 获取店铺对应的商家ID
        Optional<Store> storeOpt = storeRepository.findById(storeId);
        if (storeOpt.isEmpty()) {
            throw TomatoMallException.storeNotFind();
        }
        Integer merchantId = storeOpt.get().getMerchantId();

        // 确保user1Id是较小ID（发起者），user2Id是较大ID
        Integer user1Id = Math.min(customerId, merchantId);
        Integer user2Id = Math.max(customerId, merchantId);

        Optional<ChatSession> existingSession = chatSessionRepository.findByUser1IdAndUser2IdAndStoreId(user1Id, user2Id, storeId);
        if (existingSession.isPresent()) {
            return existingSession.get();
        }

        // 创建新会话
        ChatSession session = new ChatSession();
        session.setUser1Id(user1Id);
        session.setUser2Id(user2Id);
        session.setStoreId(storeId);

        return chatSessionRepository.save(session);
    }

    @Override
    @Transactional
    public ChatSession createOrGetSessionWithCustomer(Integer merchantId, Integer customerId) {
        // 查找商家是否有店铺
        List<Store> merchantStores = storeRepository.findByMerchantId(merchantId);
        if (merchantStores.isEmpty()) {
            throw new TomatoMallException("商家暂无店铺，无法发起聊天");
        }

        // 使用第一个店铺ID创建会话
        Integer storeId = merchantStores.get(0).getId();

        // 确保user1Id是较小ID，user2Id是较大ID
        Integer user1Id = Math.min(customerId, merchantId);
        Integer user2Id = Math.max(customerId, merchantId);

        // 检查是否已存在会话
        Optional<ChatSession> existingSession = chatSessionRepository.findByUser1IdAndUser2IdAndStoreId(user1Id, user2Id, storeId);
        if (existingSession.isPresent()) {
            return existingSession.get();
        }

        // 创建新会话
        ChatSession session = new ChatSession();
        session.setUser1Id(user1Id);
        session.setUser2Id(user2Id);
        session.setStoreId(storeId);

        return chatSessionRepository.save(session);
    }

    @Override
    @Transactional
    public ChatSession createOrGetSessionWithUser(Integer userId1, Integer userId2) {
        // 验证不能和自己聊天
        if (userId1.equals(userId2)) {
            throw new TomatoMallException("不能和自己聊天");
        }

        // 验证两个用户都存在
        Optional<Account> user1Opt = accountRepository.findById(userId1);
        Optional<Account> user2Opt = accountRepository.findById(userId2);

        if (user1Opt.isEmpty() || user2Opt.isEmpty()) {
            throw new TomatoMallException("用户不存在");
        }

        // 确保user1Id是较小ID（发起者），user2Id是较大ID，保证会话唯一性
        Integer user1Id = Math.min(userId1, userId2);
        Integer user2Id = Math.max(userId1, userId2);

        // 检查是否已存在会话（用户对用户聊天没有storeId）
        Optional<ChatSession> existingSession = chatSessionRepository.findByUser1IdAndUser2IdAndStoreIdIsNull(user1Id, user2Id);
        if (existingSession.isPresent()) {
            return existingSession.get();
        }

        // 创建新会话
        ChatSession session = new ChatSession();
        session.setUser1Id(user1Id);
        session.setUser2Id(user2Id);

        // 显式设置默认值
        session.setStatus("ACTIVE");
        session.setUnreadCountUser1(0);
        session.setUnreadCountUser2(0);

        return chatSessionRepository.save(session);
    }

    @Override
    public PageResultVO<ChatMessageVO> getSessionMessages(Integer sessionId, Integer userId, Integer page, Integer pageSize) {
        // 验证用户权限
        Optional<ChatSession> sessionOpt = chatSessionRepository.findById(sessionId);
        if (sessionOpt.isEmpty()) {
            throw TomatoMallException.chatSessionNotFound();
        }

        ChatSession session = sessionOpt.get();
        if (!session.getUser1Id().equals(userId) && !session.getUser2Id().equals(userId)) {
            throw TomatoMallException.permissionDenied();
        }

        Pageable pageable = PageRequest.of(page, pageSize);
        Page<ChatMessage> messages = chatMessageRepository.findBySessionIdOrderByCreatedAtDesc(sessionId, pageable);

        List<ChatMessageVO> messageVOs = messages.getContent().stream()
                .map(this::convertToMessageVO)
                .collect(Collectors.toList());

        return new PageResultVO<>(messageVOs, messages.getTotalElements(), page, pageSize);
    }

    @Override
    @Transactional
    public ChatMessage sendMessage(Integer sessionId, Integer senderId, String content, String messageType) {
        // 验证会话存在且用户有权限
        Optional<ChatSession> sessionOpt = chatSessionRepository.findById(sessionId);
        if (sessionOpt.isEmpty()) {
            throw TomatoMallException.chatSessionNotFound();
        }

        ChatSession session = sessionOpt.get();

        // 验证发送者是会话参与者
        if (!session.getUser1Id().equals(senderId) && !session.getUser2Id().equals(senderId)) {
            // 用户不是该会话的参与者
            throw TomatoMallException.permissionDenied();
        }

        // 根据发送者ID动态确定角色（需要查询用户角色）
        Optional<Account> senderOpt = accountRepository.findById(senderId);
        if (senderOpt.isEmpty()) {
            throw TomatoMallException.permissionDenied();
        }

        String actualSenderRole = senderOpt.get().getRole().name();

        // 创建消息
        ChatMessage message = new ChatMessage();
        message.setSessionId(sessionId);
        message.setSenderId(senderId);
        message.setSenderRole(actualSenderRole);

        // 设置接收者ID（另一个参与者）
        Integer receiverId = session.getUser1Id().equals(senderId) ?
            session.getUser2Id() : session.getUser1Id();
        message.setReceiverId(receiverId);

        message.setContent(content);
        message.setMessageType(messageType);

        ChatMessage savedMessage = chatMessageRepository.save(message);

        // 更新会话的最后消息信息
        session.setLastMessage(content);
        session.setLastMessageTime(savedMessage.getCreatedAt());

        // 更新未读消息计数
        boolean isParticipant1 = session.getUser1Id().equals(senderId);
        if (isParticipant1) {
            session.setUnreadCountUser2(session.getUnreadCountUser2() + 1);
        } else {
            session.setUnreadCountUser1(session.getUnreadCountUser1() + 1);
        }

        chatSessionRepository.save(session);

        // 通过WebSocket推送消息和更新的会话信息
        ChatMessageVO messageVO = convertToMessageVO(savedMessage);
        ChatSessionVO sessionVO = convertToSessionVO(session);

        // 创建复合推送对象，包含消息和更新的会话状态
        Map<String, Object> pushData = new HashMap<>();
        pushData.put("message", messageVO);
        pushData.put("updatedSession", sessionVO);

        String receiverUserId = String.valueOf(session.getUser1Id().equals(senderId) ?
            session.getUser2Id() : session.getUser1Id());
        String senderUserId = String.valueOf(senderId);

        // 使用与通知功能一致的队列路径推送复合对象给接收方
        try {
            simpMessagingTemplate.convertAndSendToUser(
                receiverUserId,
                "/queue/chat",
                pushData
            );
            System.out.println("[CHAT WS] Sent to receiver: " + receiverUserId + " via /queue/chat with message and session");
        } catch (Exception e) {
            System.out.println("[CHAT WS] Failed to send to receiver " + receiverUserId + ": " + e.getMessage());
        }

        // 推送给自己，确保发送方能看到自己的消息（发送方不需要更新会话状态）
        try {
            simpMessagingTemplate.convertAndSendToUser(
                senderUserId,
                "/queue/chat",
                messageVO
            );
            System.out.println("[CHAT WS] Sent to sender: " + senderUserId + " via /queue/chat with message only");
        } catch (Exception e) {
            System.out.println("[CHAT WS] Failed to send to sender " + senderUserId + ": " + e.getMessage());
        }

        return savedMessage;
    }

    @Override
    @Transactional
    public void markSessionAsRead(Integer sessionId, Integer userId) {
        Optional<ChatSession> sessionOpt = chatSessionRepository.findById(sessionId);
        if (sessionOpt.isEmpty()) {
            return;
        }

        ChatSession session = sessionOpt.get();
        // 验证用户是会话参与者
        if (!session.getUser1Id().equals(userId) && !session.getUser2Id().equals(userId)) {
            throw TomatoMallException.permissionDenied();
        }

        // 根据用户ID重置对应的未读计数
        if (session.getUser1Id().equals(userId)) {
            session.setUnreadCountUser1(0);
        } else {
            session.setUnreadCountUser2(0);
        }

        chatSessionRepository.save(session);
    }

    @Override
    @Transactional
    public void markAllSessionsAsRead(Integer userId) {
        List<ChatSession> sessions = chatSessionRepository.findActiveSessionsByUserId(userId);
        for (ChatSession session : sessions) {
            if (session.getUser1Id().equals(userId)) {
                session.setUnreadCountUser1(0);
            } else {
                session.setUnreadCountUser2(0);
            }
        }
        chatSessionRepository.saveAll(sessions);
    }

    @Override
    public long getTotalUnreadCount(Integer userId) {
        return chatSessionRepository.countTotalUnreadByUserId(userId);
    }

    @Override
    @Transactional
    public void archiveSession(Integer sessionId, Integer userId) {
        Optional<ChatSession> sessionOpt = chatSessionRepository.findById(sessionId);
        if (sessionOpt.isEmpty()) {
            return;
        }

        ChatSession session = sessionOpt.get();
        if (!session.getUser1Id().equals(userId) && !session.getUser2Id().equals(userId)) {
            throw TomatoMallException.permissionDenied();
        }

        session.setStatus("ARCHIVED");
        chatSessionRepository.save(session);
    }

    private ChatSessionVO convertToSessionVO(ChatSession session) {
        ChatSessionVO vo = new ChatSessionVO();
        vo.setId(session.getId());
        vo.setStoreId(session.getStoreId());
        vo.setLastMessage(session.getLastMessage());
        vo.setLastMessageTime(session.getLastMessageTime());
        vo.setStatus(session.getStatus());

        // 设置参与者信息（动态判断角色）
        Integer user1Id = session.getUser1Id();
        Integer user2Id = session.getUser2Id();

        // 获取参与者信息
        Optional<Account> participant1Opt = accountRepository.findById(user1Id);
        Optional<Account> participant2Opt = accountRepository.findById(user2Id);

        // 根据用户角色动态分配customer和merchant
        if (participant1Opt.isPresent() && participant2Opt.isPresent()) {
            Account participant1 = participant1Opt.get();
            Account participant2 = participant2Opt.get();

            // 如果participant1是商家，participant2是顾客
            if ("MERCHANT".equals(participant1.getRole().name())) {
                vo.setMerchantId(user1Id);
                vo.setCustomerId(user2Id);
                vo.setMerchantName(participant1.getName());
                vo.setMerchantAvatar(participant1.getAvatar());
                vo.setCustomerName(participant2.getName());
                vo.setCustomerAvatar(participant2.getAvatar());
                vo.setUnreadCountMerchant(session.getUnreadCountUser1());
                vo.setUnreadCountCustomer(session.getUnreadCountUser2());
            }
            // 如果participant2是商家，participant1是顾客
            else if ("MERCHANT".equals(participant2.getRole().name())) {
                vo.setMerchantId(user2Id);
                vo.setCustomerId(user1Id);
                vo.setMerchantName(participant2.getName());
                vo.setMerchantAvatar(participant2.getAvatar());
                vo.setCustomerName(participant1.getName());
                vo.setCustomerAvatar(participant1.getAvatar());
                vo.setUnreadCountMerchant(session.getUnreadCountUser2());
                vo.setUnreadCountCustomer(session.getUnreadCountUser1());
            }
            // 如果都是顾客或其他角色（用户对用户聊天）
            else {
                // 保持原有的ID顺序，但角色都设为顾客（前端会特殊处理）
                vo.setCustomerId(user1Id);
                vo.setMerchantId(user2Id);
                vo.setCustomerName(participant1.getName());
                vo.setCustomerAvatar(participant1.getAvatar());
                vo.setMerchantName(participant2.getName());
                vo.setMerchantAvatar(participant2.getAvatar());
                vo.setUnreadCountCustomer(session.getUnreadCountUser1());
                vo.setUnreadCountMerchant(session.getUnreadCountUser2());
            }
        }

        // 获取店铺信息
        if (session.getStoreId() != null) {
            Optional<Store> storeOpt = storeRepository.findById(session.getStoreId());
            storeOpt.ifPresent(store -> vo.setStoreName(store.getName()));
        }

        return vo;
    }

    private ChatMessageVO convertToMessageVO(ChatMessage message) {
        ChatMessageVO vo = new ChatMessageVO();
        vo.setId(message.getId());
        vo.setSessionId(message.getSessionId());
        vo.setSenderId(message.getSenderId());
        vo.setSenderRole(message.getSenderRole());
        vo.setContent(message.getContent());
        vo.setMessageType(message.getMessageType());
        vo.setStatus(message.getStatus());
        vo.setCreatedAt(message.getCreatedAt());

        // 获取发送者信息
        Optional<Account> senderOpt = accountRepository.findById(message.getSenderId());
        if (senderOpt.isPresent()) {
            vo.setSenderName(senderOpt.get().getName());
            vo.setSenderAvatar(senderOpt.get().getAvatar());
        }

        return vo;
    }
}
