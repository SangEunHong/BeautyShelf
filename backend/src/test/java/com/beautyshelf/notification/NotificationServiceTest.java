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
import com.beautyshelf.user.UserNotificationSetting;
import com.beautyshelf.user.UserNotificationSettingRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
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
        String expectedMessage = "Test Product\uC758 \uC720\uD1B5\uAE30\uD55C\uAE4C\uC9C0 30\uC77C \uB0A8\uC558\uC2B5\uB2C8\uB2E4.";
        assertThat(d30Notification.getTitle()).isEqualTo(expectedMessage);
        assertThat(d30Notification.getMessage()).isEqualTo(expectedMessage);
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

    @Test
    public void generateNotificationsCreatesOpenedExpirationDecisionWithUnifiedMessage() {
        LocalDate baseDate = LocalDate.of(2026, 6, 30);
        ProductUnit unit = openedUnit(20L, baseDate.plusDays(30), baseDate.minusMonths(1).minusDays(1));
        when(productUnitRepository.findByUsageStatusIn(anyList())).thenReturn(List.of(unit));

        int createdCount = notificationService.generateNotifications(baseDate);

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).saveAndFlush(captor.capture());
        Notification notification = captor.getValue();
        assertThat(createdCount).isEqualTo(1);
        assertThat(notification.getNotificationType()).isEqualTo(NotificationType.OPEN_AFTER_EXPIRY_DECISION);
        assertThat(notification.getMessage()).isEqualTo("Test Product\uC758 \uAC1C\uBD09 \uD6C4 \uC0AC\uC6A9\uAE30\uD55C\uC774 \uC9C0\uB0AC\uC2B5\uB2C8\uB2E4. \uC801\uC6A9\uD560 \uAE30\uD55C\uC744 \uC120\uD0DD\uD574 \uC8FC\uC138\uC694.");
        assertThat(notification.getTitle()).isEqualTo(notification.getMessage());
    }

    @Test
    public void expiredAlertsOffStillCreatesAllRequiredThresholds() {
        LocalDate baseDate = LocalDate.of(2026, 6, 30);
        List<ProductUnit> units = List.of(
            unit(31L, baseDate.plusDays(90)), unit(32L, baseDate.plusDays(60)),
            unit(33L, baseDate.plusDays(30)), unit(34L, baseDate.plusDays(7)),
            unit(35L, baseDate), unit(36L, baseDate.minusDays(1))
        );
        when(productUnitRepository.findByUsageStatusIn(anyList())).thenReturn(units);
        UserNotificationSetting setting = mock(UserNotificationSetting.class);
        when(notificationSettingRepository.findByUserId(42L)).thenReturn(Optional.of(setting));

        assertThat(notificationService.generateNotifications(baseDate)).isEqualTo(5);
        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, org.mockito.Mockito.times(5)).saveAndFlush(captor.capture());
        assertThat(captor.getAllValues()).extracting(Notification::getNotificationType)
            .containsExactlyInAnyOrder(NotificationType.D_90, NotificationType.D_60,
                NotificationType.D_30, NotificationType.D_7, NotificationType.D_DAY);
    }

    @Test
    public void expiredAlertsOffSuppressesOpenedExpirationDecision() {
        LocalDate baseDate = LocalDate.of(2026, 6, 30);
        ProductUnit unit = openedUnit(40L, baseDate.plusDays(30), baseDate.minusMonths(1).minusDays(1));
        when(productUnitRepository.findByUsageStatusIn(anyList())).thenReturn(List.of(unit));
        UserNotificationSetting setting = mock(UserNotificationSetting.class);
        when(notificationSettingRepository.findByUserId(42L)).thenReturn(Optional.of(setting));

        assertThat(notificationService.generateNotifications(baseDate)).isZero();
        verify(notificationRepository, never()).saveAndFlush(any(Notification.class));
    }

    private ProductUnit unit(Long id, LocalDate expirationDate) {
        User user = mock(User.class);
        when(user.getId()).thenReturn(42L);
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

    private ProductUnit openedUnit(Long id, LocalDate expirationDate, LocalDate openedDate) {
        User user = mock(User.class);
        when(user.getId()).thenReturn(42L);
        Product product = mock(Product.class);
        ProductUnit unit = mock(ProductUnit.class);

        when(product.getUser()).thenReturn(user);
        when(product.getProductName()).thenReturn("Test Product");
        when(product.getPeriodAfterOpeningMonths()).thenReturn(1);
        when(unit.getId()).thenReturn(id);
        when(unit.getProduct()).thenReturn(product);
        when(unit.getExpirationDate()).thenReturn(expirationDate);
        when(unit.getOpenedDate()).thenReturn(openedDate);

        return unit;
    }
}
