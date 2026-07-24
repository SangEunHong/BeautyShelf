package com.beautyshelf.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.beautyshelf.product.Product;
import com.beautyshelf.product.ProductUnit;
import com.beautyshelf.product.ProductUnitRepository;
import com.beautyshelf.user.User;
import com.beautyshelf.user.UserNotificationSettingRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

public class NotificationServiceTest {

    private final NotificationRepository notificationRepository = mock(NotificationRepository.class);
    private final ProductUnitRepository productUnitRepository = mock(ProductUnitRepository.class);
    private final UserNotificationSettingRepository notificationSettingRepository =
        mock(UserNotificationSettingRepository.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-06-30T00:00:00Z"), ZoneId.of("Asia/Seoul"));
    private final NotificationService notificationService = new NotificationService(
        notificationRepository,
        productUnitRepository,
        notificationSettingRepository,
        clock
    );

    @Test
    public void generateNotificationsCreatesThresholdNotifications() {
        LocalDate baseDate = LocalDate.of(2026, 6, 30);
        List<ProductUnit> units = List.of(
            unit(1L, baseDate.plusDays(90)),
            unit(2L, baseDate.plusDays(60)),
            unit(3L, baseDate.plusDays(30)),
            unit(4L, baseDate.plusDays(7)),
            unit(5L, baseDate),
            unit(6L, baseDate.minusDays(1))
        );
        when(productUnitRepository.findByUsageStatusIn(anyList())).thenReturn(units);

        int createdCount = notificationService.generateNotifications(baseDate);

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, org.mockito.Mockito.times(6)).saveAndFlush(captor.capture());
        assertThat(createdCount).isEqualTo(6);
        assertThat(captor.getAllValues())
            .extracting(Notification::getNotificationType)
            .containsExactlyInAnyOrder(
                NotificationType.D_90,
                NotificationType.D_60,
                NotificationType.D_30,
                NotificationType.D_7,
                NotificationType.D_DAY,
                NotificationType.EXPIRED
            );
        Notification d30Notification = captor.getAllValues().stream()
            .filter(notification -> notification.getNotificationType() == NotificationType.D_30)
            .findFirst()
            .orElseThrow();
        assertThat(d30Notification.getTitle()).isEqualTo("\uAD8C\uC7A5 \uC0AC\uC6A9\uC77C\uAE4C\uC9C0 30\uC77C \uB0A8\uC558\uC5B4\uC694");
        assertThat(d30Notification.getMessage()).isEqualTo(
            "Test Product\uC758 \uAD8C\uC7A5 \uC0AC\uC6A9\uC77C\uC740 2026-07-30\uC785\uB2C8\uB2E4."
        );
    }

    @Test
    public void generateNotificationsSkipsDuplicateUnitAndType() {
        LocalDate baseDate = LocalDate.of(2026, 6, 30);
        ProductUnit unit = unit(10L, baseDate.plusDays(30));
        when(productUnitRepository.findByUsageStatusIn(anyList())).thenReturn(List.of(unit));
        when(notificationRepository.existsByProductUnitIdAndNotificationTypeAndTargetDate(
            10L,
            NotificationType.D_30,
            baseDate.plusDays(30)
        ))
            .thenReturn(true);

        int createdCount = notificationService.generateNotifications(baseDate);

        assertThat(createdCount).isZero();
        verify(notificationRepository, never()).saveAndFlush(any(Notification.class));
    }

    private ProductUnit unit(Long id, LocalDate expirationDate) {
        User user = mock(User.class);
        Product product = mock(Product.class);
        ProductUnit unit = mock(ProductUnit.class);

        when(product.getUser()).thenReturn(user);
        when(product.getProductName()).thenReturn("Test Product");
        when(product.getPeriodAfterOpeningMonths()).thenReturn(null);
        when(unit.getId()).thenReturn(id);
        when(unit.getProduct()).thenReturn(product);
        when(unit.getExpirationDate()).thenReturn(expirationDate);
        when(unit.getOpenedDate()).thenReturn(null);

        return unit;
    }
}
