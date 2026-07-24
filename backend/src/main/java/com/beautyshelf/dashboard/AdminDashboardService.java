package com.beautyshelf.dashboard;

import com.beautyshelf.category.CategoryRepository;
import com.beautyshelf.chatbot.KakaoChatbotUserRepository;
import com.beautyshelf.product.ProductUnitRepository;
import com.beautyshelf.product.UsageStatus;
import com.beautyshelf.product.UsageStatusCountProjection;
import com.beautyshelf.user.LoginType;
import com.beautyshelf.user.UserRepository;
import com.beautyshelf.user.UserRole;
import com.beautyshelf.user.UserStatus;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminDashboardService {

    private static final List<UserStatus> MANAGED_STATUSES = List.of(UserStatus.ACTIVE, UserStatus.SUSPENDED);

    private final UserRepository userRepository;
    private final ProductUnitRepository productUnitRepository;
    private final KakaoChatbotUserRepository chatbotUserRepository;
    private final CategoryRepository categoryRepository;

    public AdminDashboardService(
        UserRepository userRepository,
        ProductUnitRepository productUnitRepository,
        KakaoChatbotUserRepository chatbotUserRepository,
        CategoryRepository categoryRepository
    ) {
        this.userRepository = userRepository;
        this.productUnitRepository = productUnitRepository;
        this.chatbotUserRepository = chatbotUserRepository;
        this.categoryRepository = categoryRepository;
    }

    @Transactional(readOnly = true)
    public AdminDashboardResponse getDashboard() {
        long currentUsers = userRepository.countByRoleAndStatusIn(UserRole.USER, MANAGED_STATUSES);
        long activeUsers = userRepository.countByRoleAndStatus(UserRole.USER, UserStatus.ACTIVE);
        long suspendedUsers = userRepository.countByRoleAndStatus(UserRole.USER, UserStatus.SUSPENDED);
        long localUsers = userRepository.countByRoleAndLoginTypeAndStatusIn(
            UserRole.USER,
            LoginType.LOCAL,
            MANAGED_STATUSES
        );
        long kakaoUsers = userRepository.countByRoleAndLoginTypeAndStatusIn(
            UserRole.USER,
            LoginType.KAKAO,
            MANAGED_STATUSES
        );
        long chatbotConnectedUsers = chatbotUserRepository.countConnectedUsers(UserRole.USER, MANAGED_STATUSES);

        long totalProductUnits = productUnitRepository.countForUsers(UserRole.USER, MANAGED_STATUSES);
        Map<UsageStatus, Long> statusCounts = emptyUsageStatusCounts();
        for (UsageStatusCountProjection projection
            : productUnitRepository.countByUsageStatusForUsers(UserRole.USER, MANAGED_STATUSES)) {
            statusCounts.put(projection.getStatus(), projection.getCount());
        }

        long totalCategories = categoryRepository.count();
        long activeCategories = categoryRepository.countByActiveTrue();

        return new AdminDashboardResponse(
            new AdminDashboardResponse.UserStatistics(
                currentUsers,
                activeUsers,
                suspendedUsers,
                localUsers,
                kakaoUsers,
                chatbotConnectedUsers
            ),
            new AdminDashboardResponse.ProductUnitStatistics(totalProductUnits, statusCounts),
            new AdminDashboardResponse.CategoryStatistics(
                totalCategories,
                activeCategories,
                totalCategories - activeCategories
            ),
            userRepository.findTop5ByRoleAndStatusInOrderByCreatedAtDesc(UserRole.USER, MANAGED_STATUSES)
                .stream()
                .map(AdminDashboardResponse.RecentUser::from)
                .toList()
        );
    }

    private Map<UsageStatus, Long> emptyUsageStatusCounts() {
        Map<UsageStatus, Long> counts = new EnumMap<>(UsageStatus.class);
        for (UsageStatus status : UsageStatus.values()) {
            counts.put(status, 0L);
        }
        return counts;
    }
}
