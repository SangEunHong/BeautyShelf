package com.beautyshelf.health;

import java.time.LocalDateTime;

public record HealthResponse(
    String status,
    String service,
    LocalDateTime checkedAt
) {
}
