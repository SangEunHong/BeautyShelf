package com.beautyshelf.chatbot;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatbotConversationLogRepository extends JpaRepository<ChatbotConversationLog, Long> {

    void deleteByUserId(Long userId);
}
