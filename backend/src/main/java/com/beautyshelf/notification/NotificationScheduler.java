package com.beautyshelf.notification;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class NotificationScheduler {

    private static final Logger log = LoggerFactory.getLogger(NotificationScheduler.class);
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final NotificationService notificationService;
    private final Clock clock;

    public NotificationScheduler(NotificationService notificationService, Clock clock) {
        this.notificationService = notificationService;
        this.clock = clock;
    }

    @Scheduled(cron = "0 * * * * *", zone = "Asia/Seoul")
    public void generateDailyNotifications() {
        LocalDateTime now = LocalDateTime.ofInstant(clock.instant(), SEOUL);
        LocalTime currentMinute = now.toLocalTime().truncatedTo(ChronoUnit.MINUTES);

        for (Long userId : notificationService.findEnabledUserIdsByAlertTime(currentMinute)) {
            try {
                notificationService.generateNotificationsForUser(userId, now.toLocalDate());
            } catch (RuntimeException exception) {
                log.error("Failed to generate scheduled notifications for user {}.", userId, exception);
            }
        }
    }
}
