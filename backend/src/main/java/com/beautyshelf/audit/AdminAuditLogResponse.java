package com.beautyshelf.audit;

import java.time.LocalDateTime;

public record AdminAuditLogResponse(Long id, String actorName, String actorEmail, String area,
                                    String action, String target, String detail, LocalDateTime createdAt) {
    public static AdminAuditLogResponse from(AdminAuditLog log) {
        return new AdminAuditLogResponse(log.getId(), log.getActorName(), log.getActorEmail(), log.getArea(),
            log.getAction(), log.getTarget(), log.getDetail(), log.getCreatedAt());
    }
}
