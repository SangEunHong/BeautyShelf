package com.beautyshelf.dashboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.beautyshelf.category.CategoryRepository;
import com.beautyshelf.chatbot.KakaoChatbotUserRepository;
import com.beautyshelf.product.ProductUnitRepository;
import com.beautyshelf.product.ProductRepository;
import com.beautyshelf.product.UsageStatus;
import com.beautyshelf.product.UsageStatusCountProjection;
import com.beautyshelf.user.LoginType;
import com.beautyshelf.user.User;
import com.beautyshelf.user.UserRepository;
import com.beautyshelf.user.UserRole;
import com.beautyshelf.user.UserStatus;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class AdminDashboardServiceTest {

    private final UserRepository userRepository = mock(UserRepository.class);
    private final ProductUnitRepository productUnitRepository = mock(ProductUnitRepository.class);
    private final KakaoChatbotUserRepository chatbotUserRepository = mock(KakaoChatbotUserRepository.class);
    private final CategoryRepository categoryRepository = mock(CategoryRepository.class);
    private final ProductRepository productRepository = mock(ProductRepository.class);
    private final AdminDashboardService service = new AdminDashboardService(
        userRepository,
        productUnitRepository,
        chatbotUserRepository,
        categoryRepository,
        productRepository
    );

    @Test
    void dashboardCountsOnlyCurrentUserAccountsAndFillsEveryUnitStatus() {
        List<UserStatus> managedStatuses = List.of(UserStatus.ACTIVE, UserStatus.SUSPENDED);
        UsageStatusCountProjection unopened = usageStatusCount(UsageStatus.UNOPENED, 4L);
        User recentUser = user(7L, "recent@example.com", LoginType.LOCAL, UserStatus.ACTIVE);

        when(userRepository.countByRoleAndStatusIn(UserRole.USER, managedStatuses)).thenReturn(12L);
        when(userRepository.countByRoleAndStatus(UserRole.USER, UserStatus.ACTIVE)).thenReturn(10L);
        when(userRepository.countByRoleAndStatus(UserRole.USER, UserStatus.SUSPENDED)).thenReturn(2L);
        when(userRepository.countByRoleAndLoginTypeAndStatusIn(UserRole.USER, LoginType.LOCAL, managedStatuses))
            .thenReturn(8L);
        when(userRepository.countByRoleAndLoginTypeAndStatusIn(UserRole.USER, LoginType.KAKAO, managedStatuses))
            .thenReturn(4L);
        when(chatbotUserRepository.countConnectedUsers(UserRole.USER, managedStatuses)).thenReturn(3L);
        when(productUnitRepository.countForUsers(UserRole.USER, managedStatuses)).thenReturn(9L);
        when(productUnitRepository.countByUsageStatusForUsers(UserRole.USER, managedStatuses))
            .thenReturn(List.of(unopened));
        when(categoryRepository.count()).thenReturn(6L);
        when(categoryRepository.countByActiveTrue()).thenReturn(5L);
        when(userRepository.findTop5ByRoleAndStatusInOrderByCreatedAtDesc(UserRole.USER, managedStatuses))
            .thenReturn(List.of(recentUser));

        AdminDashboardResponse result = service.getDashboard();

        assertThat(result.userStatistics().currentUsers()).isEqualTo(12L);
        assertThat(result.userStatistics().activeUsers()).isEqualTo(10L);
        assertThat(result.userStatistics().suspendedUsers()).isEqualTo(2L);
        assertThat(result.userStatistics().chatbotConnectedUsers()).isEqualTo(3L);
        assertThat(result.productUnitStatistics().totalProductUnits()).isEqualTo(9L);
        assertThat(result.productUnitStatistics().statusCounts())
            .containsEntry(UsageStatus.UNOPENED, 4L)
            .containsEntry(UsageStatus.IN_USE, 0L)
            .containsEntry(UsageStatus.FINISHED, 0L)
            .containsEntry(UsageStatus.DISCARDED, 0L);
        assertThat(result.categoryStatistics().inactiveCategories()).isEqualTo(1L);
        assertThat(result.recentUsers()).singleElement().satisfies(user -> {
            assertThat(user.id()).isEqualTo(7L);
            assertThat(user.email()).isEqualTo("recent@example.com");
        });

        verify(userRepository).countByRoleAndStatusIn(UserRole.USER, managedStatuses);
        verify(productUnitRepository).countForUsers(UserRole.USER, managedStatuses);
    }

    private UsageStatusCountProjection usageStatusCount(UsageStatus status, long count) {
        UsageStatusCountProjection projection = mock(UsageStatusCountProjection.class);
        when(projection.getStatus()).thenReturn(status);
        when(projection.getCount()).thenReturn(count);
        return projection;
    }

    private User user(Long id, String email, LoginType loginType, UserStatus status) {
        User user = new User(email, "encoded", "Recent", loginType);
        ReflectionTestUtils.setField(user, "id", id);
        ReflectionTestUtils.setField(user, "status", status);
        ReflectionTestUtils.setField(user, "createdAt", LocalDateTime.of(2026, 7, 21, 10, 0));
        return user;
    }
}
