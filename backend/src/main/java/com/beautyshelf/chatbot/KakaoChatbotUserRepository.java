package com.beautyshelf.chatbot;

import com.beautyshelf.user.UserRole;
import com.beautyshelf.user.UserStatus;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface KakaoChatbotUserRepository extends JpaRepository<KakaoChatbotUser, Long> {

    void deleteByUserId(Long userId);

    Optional<KakaoChatbotUser> findByBotUserKeyAndActiveTrue(String botUserKey);

    Optional<KakaoChatbotUser> findByBotUserKey(String botUserKey);

    Optional<KakaoChatbotUser> findByUserId(Long userId);

    boolean existsByUserIdAndActiveTrue(Long userId);

    @Query("""
        select distinct chatbotUser.user.id
        from KakaoChatbotUser chatbotUser
        where chatbotUser.active = true
        and chatbotUser.user.id in :userIds
        """)
    List<Long> findActiveUserIds(@Param("userIds") Collection<Long> userIds);

    @Query("""
        select count(distinct chatbotUser.user.id)
        from KakaoChatbotUser chatbotUser
        where chatbotUser.active = true
        and chatbotUser.user.role = :role
        and chatbotUser.user.status in :statuses
        """)
    long countConnectedUsers(
        @Param("role") UserRole role,
        @Param("statuses") Collection<UserStatus> statuses
    );
}
