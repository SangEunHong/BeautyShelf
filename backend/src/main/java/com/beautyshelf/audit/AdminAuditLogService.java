package com.beautyshelf.audit;

import com.beautyshelf.common.api.AdminPageResponse;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Locale;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class AdminAuditLogService {
    private final AdminAuditLogRepository repository;
    public AdminAuditLogService(AdminAuditLogRepository repository) { this.repository = repository; }

    @Transactional(readOnly = true)
    public AdminPageResponse<AdminAuditLogResponse> getLogs(String query, String area, LocalDate from, LocalDate to, int page, int size) {
        if (page < 0 || size < 1 || size > 100) throw new IllegalArgumentException("Invalid page request.");
        String normalized = StringUtils.hasText(query) ? "%" + query.trim().toLowerCase(Locale.ROOT) + "%" : null;
        LocalDateTime fromAt = from == null ? null : from.atStartOfDay();
        LocalDateTime toAt = to == null ? null : to.plusDays(1).atTime(LocalTime.MIDNIGHT);
        return AdminPageResponse.from(repository.search(normalized, StringUtils.hasText(area) ? area : null, fromAt, toAt,
            PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"))).map(AdminAuditLogResponse::from));
    }
    @Transactional(readOnly = true)
    public AdminAuditLogSummary summary() {
        return new AdminAuditLogSummary(repository.countByArea("MEMBER"), repository.countByArea("CATEGORY"), repository.countByArea("PRODUCT"), repository.countByArea("NOTIFICATION"));
    }
    @Transactional
    public void record(String actorName, String actorEmail, String area, String action, String target, String detail) {
        repository.save(new AdminAuditLog(actorName, actorEmail, area, action, target, detail));
    }
    public record AdminAuditLogSummary(long member, long category, long product, long notification) { }
}
