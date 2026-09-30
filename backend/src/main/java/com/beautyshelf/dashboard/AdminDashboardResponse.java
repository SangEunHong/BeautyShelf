package com.beautyshelf.dashboard;

import com.beautyshelf.product.UsageStatus;
import com.beautyshelf.user.LoginType;
import com.beautyshelf.user.User;
import com.beautyshelf.user.UserStatus;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public record AdminDashboardResponse(
    UserStatistics userStatistics,
    ProductUnitStatistics productUnitStatistics,
    CategoryStatistics categoryStatistics,
    List<RecentUser> recentUsers,
    long totalProducts,
    List<MonthlySignup> monthlySignups
) {

    public record UserStatistics(
        long currentUsers,
        long activeUsers,
        long suspendedUsers,
        long localUsers,
        long kakaoUsers,
        long chatbotConnectedUsers
    ) {
    }

    public record ProductUnitStatistics(
        long totalProductUnits,
        Map<UsageStatus, Long> statusCounts
    ) {
    }

    public record CategoryStatistics(
        long totalCategories,
        long activeCategories,
        long inactiveCategories
    ) {
    }

    public record RecentUser(
        Long id,
        String email,
        String nickname,
        LoginType loginType,
        UserStatus status,
        LocalDateTime createdAt
    ) {

        static RecentUser from(User user) {
            return new RecentUser(
                user.getId(),
                user.getEmail(),
                user.getNickname(),
                user.getLoginType(),
                user.getStatus(),
                user.getCreatedAt()
            );
        }
    }

    public record MonthlySignup(String month, long count) { }
}
