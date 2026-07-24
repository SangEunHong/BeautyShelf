package com.beautyshelf.withdrawal;

import java.time.LocalDateTime;

public class RejoinCooldownActiveException extends RuntimeException {
    private final LocalDateTime availableAt;
    public RejoinCooldownActiveException(LocalDateTime availableAt) {
        super("탈퇴 후 7일이 지나야 다시 가입할 수 있습니다.");
        this.availableAt = availableAt;
    }
    public LocalDateTime getAvailableAt() { return availableAt; }
}
