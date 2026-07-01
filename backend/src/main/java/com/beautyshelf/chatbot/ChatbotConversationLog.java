package com.beautyshelf.chatbot;

import com.beautyshelf.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "chatbot_conversation_logs")
public class ChatbotConversationLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(name = "bot_user_key", length = 100)
    private String botUserKey;

    @Column(length = 500)
    private String utterance;

    @Column(name = "intent_name", length = 100)
    private String intentName;

    @Column(name = "response_text", columnDefinition = "TEXT")
    private String responseText;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected ChatbotConversationLog() {
    }

    public ChatbotConversationLog(User user, String botUserKey, String utterance, String intentName, String responseText) {
        this.user = user;
        this.botUserKey = botUserKey;
        this.utterance = utterance;
        this.intentName = intentName;
        this.responseText = responseText;
    }

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
