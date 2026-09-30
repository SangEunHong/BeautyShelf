package com.beautyshelf.notification;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.Clock;
import java.util.Locale;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class AdminNotificationDeliveryService {
    private final NotificationDeliveryLogRepository repository;
    private final Clock clock;
    public AdminNotificationDeliveryService(NotificationDeliveryLogRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }
    @Transactional(readOnly = true)
    public AdminNotificationDeliveryResponse.Summary summary() {
        LocalDate today = LocalDate.now(clock);
        return AdminNotificationDeliveryResponse.Summary.from(repository.findAll(), today.atStartOfDay(), today.plusDays(1).atStartOfDay());
    }
    @Transactional(readOnly = true)
    public org.springframework.data.domain.Page<NotificationDeliveryLog> search(String query, String type, String status,
        LocalDate from, LocalDate to, int page, int size) {
        NotificationType parsedType = parseType(type);
        NotificationDeliveryStatus parsedStatus = parseStatus(status);
        LocalDateTime toDate = to == null ? null : to.plusDays(1).atStartOfDay();
        return repository.search(StringUtils.hasText(query) ? query.trim() : null, parsedType, parsedStatus,
            from == null ? null : from.atStartOfDay(), toDate,
            PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100), Sort.by(Sort.Direction.DESC, "createdAt")));
    }
    private NotificationType parseType(String value) { if (!StringUtils.hasText(value)) return null; return NotificationType.valueOf(value.trim().toUpperCase(Locale.ROOT)); }
    private NotificationDeliveryStatus parseStatus(String value) { if (!StringUtils.hasText(value)) return null; return NotificationDeliveryStatus.valueOf(value.trim().toUpperCase(Locale.ROOT)); }
}
