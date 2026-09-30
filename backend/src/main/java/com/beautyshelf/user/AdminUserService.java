package com.beautyshelf.user;

import com.beautyshelf.audit.AdminAuditLogService;
import com.beautyshelf.chatbot.KakaoChatbotUserRepository;
import com.beautyshelf.common.api.AdminPageResponse;
import com.beautyshelf.common.api.IdCountProjection;
import com.beautyshelf.common.error.AdminApiException;
import com.beautyshelf.product.ProductRepository;
import com.beautyshelf.product.ProductUnitRepository;
import com.beautyshelf.product.UsageStatus;
import com.beautyshelf.product.UsageStatusCountProjection;
import com.beautyshelf.social.SocialAccountRepository;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class AdminUserService {

    private static final List<UserStatus> MANAGED_STATUSES = List.of(UserStatus.ACTIVE, UserStatus.SUSPENDED);
    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
        "id",
        "email",
        "nickname",
        "loginType",
        "status",
        "createdAt",
        "statusChangedAt"
    );

    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final ProductUnitRepository productUnitRepository;
    private final KakaoChatbotUserRepository chatbotUserRepository;
    private final SocialAccountRepository socialAccountRepository;
    private final AdminAuditLogService auditLogService;

    @Autowired
    public AdminUserService(
        UserRepository userRepository,
        ProductRepository productRepository,
        ProductUnitRepository productUnitRepository,
        KakaoChatbotUserRepository chatbotUserRepository,
        SocialAccountRepository socialAccountRepository,
        AdminAuditLogService auditLogService
    ) {
        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.productUnitRepository = productUnitRepository;
        this.chatbotUserRepository = chatbotUserRepository;
        this.socialAccountRepository = socialAccountRepository;
        this.auditLogService = auditLogService;
    }

    public AdminUserService(UserRepository userRepository, ProductRepository productRepository, ProductUnitRepository productUnitRepository,
                            KakaoChatbotUserRepository chatbotUserRepository, SocialAccountRepository socialAccountRepository) {
        this(userRepository, productRepository, productUnitRepository, chatbotUserRepository, socialAccountRepository, null);
    }

    @Transactional(readOnly = true)
    public AdminPageResponse<AdminUserSummaryResponse> getUsers(
        String query,
        String loginTypeValue,
        String statusValue,
        int page,
        int size,
        String sortValue
    ) {
        validatePage(page, size);
        LoginType loginType = parseLoginType(loginTypeValue);
        UserStatus status = parseManagedStatus(statusValue);
        PageRequest pageable = PageRequest.of(page, size, parseSort(sortValue));
        String normalizedQuery = normalizeQuery(query);

        Page<User> users = userRepository.findAdminUsers(
            UserRole.USER,
            MANAGED_STATUSES,
            normalizedQuery,
            loginType,
            status,
            pageable
        );
        List<Long> userIds = users.getContent().stream().map(User::getId).toList();

        Map<Long, Long> productCounts = userIds.isEmpty()
            ? Map.of()
            : toCountMap(productRepository.countByUserIds(userIds));
        Map<Long, Long> productUnitCounts = userIds.isEmpty()
            ? Map.of()
            : toCountMap(productUnitRepository.countByUserIds(userIds));
        Set<Long> chatbotUserIds = userIds.isEmpty()
            ? Set.of()
            : new HashSet<>(chatbotUserRepository.findActiveUserIds(userIds));

        Page<AdminUserSummaryResponse> responsePage = users.map(user -> AdminUserSummaryResponse.from(
            user,
            chatbotUserIds.contains(user.getId()),
            productCounts.getOrDefault(user.getId(), 0L),
            productUnitCounts.getOrDefault(user.getId(), 0L)
        ));
        return AdminPageResponse.from(responsePage);
    }

    @Transactional(readOnly = true)
    public AdminUserDetailResponse getUser(Long userId) {
        User user = findManagedUser(userId);
        Map<UsageStatus, Long> statusCounts = emptyUsageStatusCounts();
        for (UsageStatusCountProjection projection : productUnitRepository.countByUsageStatusForUser(userId)) {
            statusCounts.put(projection.getStatus(), projection.getCount());
        }

        return AdminUserDetailResponse.from(
            user,
            socialAccountRepository.existsByUserId(userId),
            chatbotUserRepository.existsByUserIdAndActiveTrue(userId),
            productRepository.countByUserId(userId),
            productUnitRepository.countByUserId(userId),
            statusCounts
        );
    }

    @Transactional
    public AdminUserStatusResponse updateStatus(
        Long authenticatedAdminId,
        Long userId,
        AdminUserStatusUpdateRequest request
    ) {
        UserStatus requestedStatus = parseManagedStatus(request == null ? null : request.status());
        if (requestedStatus == null) {
            throw invalidUserStatus();
        }

        User user = userRepository.findByIdForUpdate(userId)
            .orElseThrow(this::userNotFound);
        if (user.getRole() == UserRole.ADMIN || user.getId().equals(authenticatedAdminId)) {
            throw new AdminApiException(
                HttpStatus.CONFLICT,
                "ADMIN_TARGET_NOT_ALLOWED",
                "관리자 계정은 회원 관리 대상이 아닙니다."
            );
        }
        if (user.getStatus() == UserStatus.WITHDRAWN) {
            throw userNotFound();
        }
        if (user.getStatus() == requestedStatus) {
            return AdminUserStatusResponse.from(user);
        }
        UserStatus previousStatus = user.getStatus();

        if (requestedStatus == UserStatus.SUSPENDED) {
            String reason = normalizeSuspendReason(request.reason());
            user.suspend(reason);
        } else if (requestedStatus == UserStatus.ACTIVE) {
            user.activate();
        } else {
            throw invalidUserStatus();
        }

        if (auditLogService != null) {
            userRepository.findById(authenticatedAdminId).ifPresent(admin -> auditLogService.record(
                admin.getNickname(), admin.getEmail(), "MEMBER",
                requestedStatus == UserStatus.SUSPENDED ? "회원 이용정지" : "이용정지 해제",
                user.getEmail(), "상태 변경: " + previousStatus.name() + " → " + requestedStatus.name()
            ));
        }
        return AdminUserStatusResponse.from(user);
    }

    private User findManagedUser(Long userId) {
        return userRepository.findById(userId)
            .filter(user -> user.getRole() == UserRole.USER)
            .filter(user -> MANAGED_STATUSES.contains(user.getStatus()))
            .orElseThrow(this::userNotFound);
    }

    private String normalizeQuery(String query) {
        if (!StringUtils.hasText(query)) {
            return null;
        }
        return "%" + query.trim().toLowerCase(Locale.ROOT) + "%";
    }

    private LoginType parseLoginType(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return LoginType.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new AdminApiException(HttpStatus.BAD_REQUEST, "INVALID_LOGIN_TYPE", "올바르지 않은 로그인 유형입니다.");
        }
    }

    private UserStatus parseManagedStatus(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            UserStatus status = UserStatus.valueOf(value.trim().toUpperCase(Locale.ROOT));
            if (!MANAGED_STATUSES.contains(status)) {
                throw invalidUserStatus();
            }
            return status;
        } catch (IllegalArgumentException exception) {
            throw invalidUserStatus();
        }
    }

    private Sort parseSort(String value) {
        String candidate = StringUtils.hasText(value) ? value.trim() : "createdAt,desc";
        String[] parts = candidate.split(",", -1);
        if (parts.length != 2 || !ALLOWED_SORT_FIELDS.contains(parts[0])) {
            throw new AdminApiException(HttpStatus.BAD_REQUEST, "INVALID_SORT", "허용되지 않은 정렬 조건입니다.");
        }

        Sort.Direction direction;
        try {
            direction = Sort.Direction.fromString(parts[1]);
        } catch (IllegalArgumentException exception) {
            throw new AdminApiException(HttpStatus.BAD_REQUEST, "INVALID_SORT", "허용되지 않은 정렬 조건입니다.");
        }
        return Sort.by(direction, parts[0]);
    }

    private void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new AdminApiException(
                HttpStatus.BAD_REQUEST,
                "INVALID_PAGE_REQUEST",
                "페이지 번호는 0 이상, 페이지 크기는 1 이상 100 이하여야 합니다."
            );
        }
    }

    private String normalizeSuspendReason(String reason) {
        if (!StringUtils.hasText(reason)) {
            throw new AdminApiException(
                HttpStatus.BAD_REQUEST,
                "SUSPEND_REASON_REQUIRED",
                "정지 사유를 입력해 주세요."
            );
        }
        String normalized = reason.trim();
        if (normalized.length() > 255) {
            throw new AdminApiException(
                HttpStatus.BAD_REQUEST,
                "SUSPEND_REASON_TOO_LONG",
                "정지 사유는 255자 이하여야 합니다."
            );
        }
        return normalized;
    }

    private Map<Long, Long> toCountMap(List<IdCountProjection> projections) {
        Map<Long, Long> counts = new HashMap<>();
        for (IdCountProjection projection : projections) {
            counts.put(projection.getId(), projection.getCount());
        }
        return counts;
    }

    private Map<UsageStatus, Long> emptyUsageStatusCounts() {
        Map<UsageStatus, Long> counts = new EnumMap<>(UsageStatus.class);
        for (UsageStatus status : UsageStatus.values()) {
            counts.put(status, 0L);
        }
        return counts;
    }

    private AdminApiException userNotFound() {
        return new AdminApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "회원을 찾을 수 없습니다.");
    }

    private AdminApiException invalidUserStatus() {
        return new AdminApiException(
            HttpStatus.BAD_REQUEST,
            "INVALID_USER_STATUS",
            "변경할 수 없는 회원 상태입니다."
        );
    }
}
