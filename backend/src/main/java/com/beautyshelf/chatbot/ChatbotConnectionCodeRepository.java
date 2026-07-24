package com.beautyshelf.chatbot;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatbotConnectionCodeRepository extends JpaRepository<ChatbotConnectionCode, Long> {

    void deleteByUserId(Long userId);

    Optional<ChatbotConnectionCode> findByCode(String code);

    boolean existsByCode(String code);
}
