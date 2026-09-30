package com.beautyshelf.ocr;

import com.beautyshelf.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "ocr_usage_logs")
public class OcrUsageLog {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = 30)
    private String provider;

    @Column(nullable = false)
    private boolean success;

    @Column(name = "detected_field_count", nullable = false)
    private int detectedFieldCount;

    @Column(name = "duration_ms", nullable = false)
    private long durationMs;

    @Column(name = "failure_code", length = 60)
    private String failureCode;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected OcrUsageLog() { }

    public OcrUsageLog(User user, String provider, boolean success, int detectedFieldCount,
                       long durationMs, String failureCode, LocalDateTime createdAt) {
        this.user = user;
        this.provider = provider;
        this.success = success;
        this.detectedFieldCount = detectedFieldCount;
        this.durationMs = durationMs;
        this.failureCode = failureCode;
        this.createdAt = createdAt;
    }

    public void completeSuccess(int detectedFieldCount, long durationMs) {
        this.success = true;
        this.detectedFieldCount = detectedFieldCount;
        this.durationMs = durationMs;
        this.failureCode = null;
    }

    public void completeFailure(String failureCode, long durationMs) {
        this.success = false;
        this.detectedFieldCount = 0;
        this.durationMs = durationMs;
        this.failureCode = failureCode;
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public String getProvider() { return provider; }
    public boolean isSuccess() { return success; }
    public int getDetectedFieldCount() { return detectedFieldCount; }
    public long getDurationMs() { return durationMs; }
    public String getFailureCode() { return failureCode; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
