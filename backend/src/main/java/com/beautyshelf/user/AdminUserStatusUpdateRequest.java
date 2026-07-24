package com.beautyshelf.user;

public record AdminUserStatusUpdateRequest(
    String status,
    String reason
) {
}
