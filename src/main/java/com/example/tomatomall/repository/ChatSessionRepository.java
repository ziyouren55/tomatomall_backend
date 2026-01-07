package com.example.tomatomall.repository;

import com.example.tomatomall.po.ChatSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ChatSessionRepository extends JpaRepository<ChatSession, Integer> {

    // 查找用户的所有聊天会话
    @Query("SELECT cs FROM ChatSession cs WHERE (cs.user1Id = ?1 OR cs.user2Id = ?1) AND cs.status = 'ACTIVE' ORDER BY cs.lastMessageTime DESC")
    List<ChatSession> findActiveSessionsByUserId(Integer userId);

    // 根据参与者和店铺查找会话（用于商家-顾客聊天）
    Optional<ChatSession> findByUser1IdAndUser2IdAndStoreId(Integer user1Id, Integer user2Id, Integer storeId);

    // 根据两个参与者查找会话（用于用户-用户聊天）
    Optional<ChatSession> findByUser1IdAndUser2IdAndStoreIdIsNull(Integer user1Id, Integer user2Id);

    // 统计用户未读消息总数
    @Query("SELECT COALESCE(SUM(CASE WHEN cs.user1Id = ?1 THEN cs.unreadCountUser1 ELSE cs.unreadCountUser2 END), 0) FROM ChatSession cs WHERE (cs.user1Id = ?1 OR cs.user2Id = ?1) AND cs.status = 'ACTIVE'")
    Integer countTotalUnreadByUserId(Integer userId);
}
