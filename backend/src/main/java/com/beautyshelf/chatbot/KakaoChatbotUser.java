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
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "kakao_chatbot_users")
public class KakaoChatbotUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "bot_user_key", nullable = false, unique = true, length = 100)
    private String botUserKey;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @Column(name = "connected_at", nullable = false)
    private LocalDateTime connectedAt;

    @Column(name = "disconnected_at")
    private LocalDateTime disconnectedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected KakaoChatbotUser() {
    }

    public KakaoChatbotUser(User user, String botUserKey, LocalDateTime connectedAt) {
        this.user = user;
        this.botUserKey = botUserKey;
        this.connectedAt = connectedAt;
        this.active = true;
    }

    public User getUser() {
        return user;
    }

    public String getBotUserKey() {
        return botUserKey;
    }

    public boolean isActive() {
        return active;
    }

    public void reconnect(User user, String botUserKey, LocalDateTime now) {
        this.user = user;
        this.botUserKey = botUserKey;
        active = true;
        connectedAt = now;
        disconnectedAt = null;
    }

    public void disconnect(LocalDateTime now) {
        active = false;
        disconnectedAt = now;
    }

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
