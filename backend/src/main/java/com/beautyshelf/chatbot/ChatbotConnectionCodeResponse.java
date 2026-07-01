package com.beautyshelf.chatbot;

import java.time.LocalDateTime;

public record ChatbotConnectionCodeResponse(
    String code,
    LocalDateTime expiresAt
) {
}
