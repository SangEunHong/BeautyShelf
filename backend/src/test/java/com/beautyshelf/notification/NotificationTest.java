package com.beautyshelf.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.beautyshelf.product.Product;
import com.beautyshelf.product.ProductUnit;
import com.beautyshelf.product.UsageDeadlinePolicy;
import com.beautyshelf.product.UsageStatus;
import com.beautyshelf.user.User;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class NotificationTest {

    @Test
    void usageDeadlineDecisionMarksNotificationAsRead() {
        Notification notification = new Notification(
            mock(User.class),
            mock(Product.class),
            mock(ProductUnit.class),
            NotificationType.OPEN_AFTER_EXPIRY_DECISION,
            LocalDate.of(2026, 9, 11),
            "title",
            "message"
        );

        notification.recordUsageDeadlineDecision(UsageDeadlineDecision.CONTINUE_UNTIL_EXPIRATION);

        assertThat(notification.isRead()).isTrue();
        assertThat(notification.getUsageDeadlineDecision())
            .isEqualTo(UsageDeadlineDecision.CONTINUE_UNTIL_EXPIRATION);
    }

    @Test
    void activeUnitCanReturnToRecommendedDeadlineAfterChoosingExpiration() {
        ProductUnit unit = new ProductUnit(
            LocalDate.of(2027, 1, 1),
            UsageStatus.IN_USE,
            LocalDate.of(2026, 1, 1),
            null,
            null
        );

        unit.useUntilExpiration();
        unit.useRecommendedDate();

        assertThat(unit.getUsageDeadlinePolicy()).isEqualTo(UsageDeadlinePolicy.RECOMMENDED_DATE);
    }
}
