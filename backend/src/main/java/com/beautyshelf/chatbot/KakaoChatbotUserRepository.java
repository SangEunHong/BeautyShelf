package com.beautyshelf.chatbot;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface KakaoChatbotUserRepository extends JpaRepository<KakaoChatbotUser, Long> {

    Optional<KakaoChatbotUser> findByBotUserKeyAndActiveTrue(String botUserKey);

    Optional<KakaoChatbotUser> findByBotUserKey(String botUserKey);

    Optional<KakaoChatbotUser> findByUserId(Long userId);

    boolean existsByUserIdAndActiveTrue(Long userId);
}
