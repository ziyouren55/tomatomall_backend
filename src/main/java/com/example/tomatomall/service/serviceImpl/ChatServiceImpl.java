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
        if (!session.getCustomerId().equals(userId) && !session.getMerchantId().equals(userId)) {
            throw TomatoMallException.permissionDenied();
        }

        return convertToSessionVO(session);
    }

    @Override
    @Transactional
    public ChatSession createOrGetSession(Integer customerId, Integer storeId) {
        Optional<ChatSession> existingSession = chatSessionRepository.findByCustomerIdAndStoreId(customerId, storeId);
        if (existingSession.isPresent()) {
            return existingSession.get();
        }

        // 创建新会话
        ChatSession session = new ChatSession();
        session.setCustomerId(customerId);
        session.setStoreId(storeId);

        // 获取店铺对应的商家ID
        Optional<Store> storeOpt = storeRepository.findById(storeId);
        if (storeOpt.isEmpty()) {
            throw TomatoMallException.storeNotFind();
        }
        session.setMerchantId(storeOpt.get().getMerchantId());
        
        // 显式设置默认值
        session.setStatus("ACTIVE");
        session.setUnreadCountCustomer(0);
        session.setUnreadCountMerchant(0);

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

        // 检查是否已存在会话
        Optional<ChatSession> existingSession = chatSessionRepository.findByCustomerIdAndStoreId(customerId, storeId);
        if (existingSession.isPresent()) {
            return existingSession.get();
        }

        // 创建新会话
        ChatSession session = new ChatSession();
        session.setCustomerId(customerId);
        session.setStoreId(storeId);
        session.setMerchantId(merchantId);
        
        // 显式设置默认值
        session.setStatus("ACTIVE");
        session.setUnreadCountCustomer(0);
        session.setUnreadCountMerchant(0);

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

        // 为了保证会话唯一性，我们需要一个虚拟的storeId
        // 使用一个特殊的规则：将两个用户ID排序后组合成一个唯一标识
        // 这样无论谁发起聊天，都能找到同一个会话
        Integer smallerId = Math.min(userId1, userId2);
        Integer largerId = Math.max(userId1, userId2);
        
        // 使用负数作为虚拟storeId，避免与真实店铺ID冲突
        // 格式：-1000000 - (smallerId * 100000 + largerId)
        Integer virtualStoreId = -1000000 - (smallerId * 100000 + largerId);

        // 检查是否已存在会话（使用customerId=smallerId, merchantId=largerId, storeId=virtualStoreId）
        Optional<ChatSession> existingSession = chatSessionRepository.findByCustomerIdAndStoreId(smallerId, virtualStoreId);
        if (existingSession.isPresent()) {
            return existingSession.get();
        }

        // 创建新会话
        ChatSession session = new ChatSession();
        session.setCustomerId(smallerId);
        session.setMerchantId(largerId);
        session.setStoreId(virtualStoreId);
        
        // 显式设置默认值
        session.setStatus("ACTIVE");
        session.setUnreadCountCustomer(0);
        session.setUnreadCountMerchant(0);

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
        if (!session.getCustomerId().equals(userId) && !session.getMerchantId().equals(userId)) {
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

        // 根据senderId确定实际的发送者角色
        String actualSenderRole;
        if (session.getCustomerId().equals(senderId)) {
            actualSenderRole = "CUSTOMER";
        } else if (session.getMerchantId().equals(senderId)) {
            actualSenderRole = "MERCHANT";
        } else {
            // 用户不是该会话的参与者
            throw TomatoMallException.permissionDenied();
        }

        // 创建消息
        ChatMessage message = new ChatMessage();
        message.setSessionId(sessionId);
        message.setSenderId(senderId);
        message.setSenderRole(actualSenderRole);
        message.setContent(content);
        message.setMessageType(messageType);
        
        // 设置接收者ID
        Integer receiverId = "CUSTOMER".equals(actualSenderRole) ? session.getMerchantId() : session.getCustomerId();
        message.setReceiverId(receiverId);

        ChatMessage savedMessage = chatMessageRepository.save(message);

        // 更新会话的最后消息信息
        session.setLastMessage(content);
        session.setLastMessageTime(savedMessage.getCreatedAt());

        // 更新未读消息计数
        boolean isCustomer = "CUSTOMER".equals(actualSenderRole);
        if (isCustomer) {
            session.setUnreadCountMerchant(session.getUnreadCountMerchant() + 1);
        } else {
            session.setUnreadCountCustomer(session.getUnreadCountCustomer() + 1);
        }

        chatSessionRepository.save(session);

        // 通过WebSocket推送消息和更新的会话信息
        ChatMessageVO messageVO = convertToMessageVO(savedMessage);
        ChatSessionVO sessionVO = convertToSessionVO(session);

        // 创建复合推送对象，包含消息和更新的会话状态
        Map<String, Object> pushData = new HashMap<>();
        pushData.put("message", messageVO);
        pushData.put("updatedSession", sessionVO);

        String receiverUserId = String.valueOf(isCustomer ? session.getMerchantId() : session.getCustomerId());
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
        if (session.getCustomerId().equals(userId)) {
            session.setUnreadCountCustomer(0);
        } else if (session.getMerchantId().equals(userId)) {
            session.setUnreadCountMerchant(0);
        } else {
            throw TomatoMallException.permissionDenied();
        }

        chatSessionRepository.save(session);
    }

    @Override
    @Transactional
    public void markAllSessionsAsRead(Integer userId) {
        List<ChatSession> sessions = chatSessionRepository.findActiveSessionsByUserId(userId);
        for (ChatSession session : sessions) {
            if (session.getCustomerId().equals(userId)) {
                session.setUnreadCountCustomer(0);
            } else {
                session.setUnreadCountMerchant(0);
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
        if (!session.getCustomerId().equals(userId) && !session.getMerchantId().equals(userId)) {
            throw TomatoMallException.permissionDenied();
        }

        session.setStatus("ARCHIVED");
        chatSessionRepository.save(session);
    }

    private ChatSessionVO convertToSessionVO(ChatSession session) {
        ChatSessionVO vo = new ChatSessionVO();
        vo.setId(session.getId());
        vo.setCustomerId(session.getCustomerId());
        vo.setMerchantId(session.getMerchantId());
        vo.setStoreId(session.getStoreId());
        vo.setLastMessage(session.getLastMessage());
        vo.setLastMessageTime(session.getLastMessageTime());
        vo.setUnreadCountCustomer(session.getUnreadCountCustomer());
        vo.setUnreadCountMerchant(session.getUnreadCountMerchant());
        vo.setStatus(session.getStatus());

        // 获取店铺信息
        Optional<Store> storeOpt = storeRepository.findById(session.getStoreId());
        storeOpt.ifPresent(store -> vo.setStoreName(store.getName()));

        // 获取用户信息
        Optional<Account> customerOpt = accountRepository.findById(session.getCustomerId());
        if (customerOpt.isPresent()) {
            vo.setCustomerName(customerOpt.get().getName());
            vo.setCustomerAvatar(customerOpt.get().getAvatar());
        }

        Optional<Account> merchantOpt = accountRepository.findById(session.getMerchantId());
        if (merchantOpt.isPresent()) {
            vo.setMerchantName(merchantOpt.get().getName());
            vo.setMerchantAvatar(merchantOpt.get().getAvatar());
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
