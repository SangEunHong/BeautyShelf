package com.beautyshelf.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.beautyshelf.chatbot.KakaoChatbotUserRepository;
import com.beautyshelf.common.api.AdminPageResponse;
import com.beautyshelf.common.api.IdCountProjection;
import com.beautyshelf.common.error.AdminApiException;
import com.beautyshelf.product.ProductRepository;
import com.beautyshelf.product.ProductUnitRepository;
import com.beautyshelf.product.UsageStatus;
import com.beautyshelf.product.UsageStatusCountProjection;
import com.beautyshelf.social.SocialAccountRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

class AdminUserServiceTest {

    private final UserRepository userRepository = mock(UserRepository.class);
    private final ProductRepository productRepository = mock(ProductRepository.class);
    private final ProductUnitRepository productUnitRepository = mock(ProductUnitRepository.class);
    private final KakaoChatbotUserRepository chatbotUserRepository = mock(KakaoChatbotUserRepository.class);
    private final SocialAccountRepository socialAccountRepository = mock(SocialAccountRepository.class);
    private final AdminUserService service = new AdminUserService(
        userRepository,
        productRepository,
        productUnitRepository,
        chatbotUserRepository,
        socialAccountRepository
    );

    @Test
    void listNormalizesFiltersAndCombinesBatchCounts() {
        User user = user(11L, "member@example.com", LoginType.KAKAO, UserRole.USER, UserStatus.ACTIVE);
        PageRequest request = PageRequest.of(0, 20);
        IdCountProjection productCount = idCount(11L, 2L);
        IdCountProjection productUnitCount = idCount(11L, 4L);
        when(userRepository.findAdminUsers(
            UserRole.USER,
            List.of(UserStatus.ACTIVE, UserStatus.SUSPENDED),
            "%member%",
            LoginType.KAKAO,
            UserStatus.ACTIVE,
            request.withSort(org.springframework.data.domain.Sort.by(
                org.springframework.data.domain.Sort.Direction.DESC,
                "createdAt"
            ))
        )).thenReturn(new PageImpl<>(List.of(user), request, 1));
        when(productRepository.countByUserIds(List.of(11L))).thenReturn(List.of(productCount));
        when(productUnitRepository.countByUserIds(List.of(11L))).thenReturn(List.of(productUnitCount));
        when(chatbotUserRepository.findActiveUserIds(List.of(11L))).thenReturn(List.of(11L));

        AdminPageResponse<AdminUserSummaryResponse> result = service.getUsers(
            " Member ",
            "kakao",
            "active",
            0,
            20,
            "createdAt,desc"
        );

        assertThat(result.totalElements()).isEqualTo(1L);
        assertThat(result.content()).singleElement().satisfies(summary -> {
            assertThat(summary.id()).isEqualTo(11L);
            assertThat(summary.chatbotConnected()).isTrue();
            assertThat(summary.productCount()).isEqualTo(2L);
            assertThat(summary.productUnitCount()).isEqualTo(4L);
        });
        verify(productRepository).countByUserIds(List.of(11L));
        verify(productUnitRepository).countByUserIds(List.of(11L));
    }

    @Test
    void listRejectsOversizedPageAndUnknownSort() {
        assertThatThrownBy(() -> service.getUsers(null, null, null, 0, 101, "createdAt,desc"))
            .isInstanceOfSatisfying(AdminApiException.class, error ->
                assertThat(error.getCode()).isEqualTo("INVALID_PAGE_REQUEST")
            );
        assertThatThrownBy(() -> service.getUsers(null, null, null, 0, 20, "password,asc"))
            .isInstanceOfSatisfying(AdminApiException.class, error ->
                assertThat(error.getCode()).isEqualTo("INVALID_SORT")
            );
    }

    @Test
    void detailReturnsSafeCountsAndExcludesAdministrativeSecrets() throws Exception {
        User user = user(21L, "detail@example.com", LoginType.LOCAL, UserRole.USER, UserStatus.ACTIVE);
        UsageStatusCountProjection inUseCount = usageStatusCount(UsageStatus.IN_USE, 2L);
        when(userRepository.findById(21L)).thenReturn(Optional.of(user));
        when(productRepository.countByUserId(21L)).thenReturn(3L);
        when(productUnitRepository.countByUserId(21L)).thenReturn(5L);
        when(productUnitRepository.countByUsageStatusForUser(21L))
            .thenReturn(List.of(inUseCount));
        when(socialAccountRepository.existsByUserId(21L)).thenReturn(true);
        when(chatbotUserRepository.existsByUserIdAndActiveTrue(21L)).thenReturn(true);

        AdminUserDetailResponse result = service.getUser(21L);

        assertThat(result.socialConnected()).isTrue();
        assertThat(result.chatbotConnected()).isTrue();
        assertThat(result.productCount()).isEqualTo(3L);
        assertThat(result.productUnitCount()).isEqualTo(5L);
        assertThat(result.productUnitStatusCounts())
            .containsEntry(UsageStatus.IN_USE, 2L)
            .containsEntry(UsageStatus.UNOPENED, 0L);

        String json = new ObjectMapper().findAndRegisterModules().writeValueAsString(result);
        assertThat(json)
            .doesNotContain("password")
            .doesNotContain("providerUserId")
            .doesNotContain("identifierHash")
            .doesNotContain("botUserKey");
    }

    @Test
    void detailTreatsAdminAndDeletedUsersAsNotFound() {
        User admin = user(30L, "admin@example.com", LoginType.LOCAL, UserRole.ADMIN, UserStatus.ACTIVE);
        when(userRepository.findById(30L)).thenReturn(Optional.of(admin));
        when(userRepository.findById(31L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getUser(30L))
            .isInstanceOfSatisfying(AdminApiException.class, error ->
                assertThat(error.getCode()).isEqualTo("USER_NOT_FOUND")
            );
        assertThatThrownBy(() -> service.getUser(31L))
            .isInstanceOfSatisfying(AdminApiException.class, error ->
                assertThat(error.getCode()).isEqualTo("USER_NOT_FOUND")
            );
    }

    @Test
    void statusChangeSuspendsAndReactivatesManagedUser() {
        User user = user(40L, "status@example.com", LoginType.LOCAL, UserRole.USER, UserStatus.ACTIVE);
        when(userRepository.findByIdForUpdate(40L)).thenReturn(Optional.of(user));

        AdminUserStatusResponse suspended = service.updateStatus(
            99L,
            40L,
            new AdminUserStatusUpdateRequest("SUSPENDED", "  policy violation  ")
        );
        assertThat(suspended.status()).isEqualTo(UserStatus.SUSPENDED);
        assertThat(suspended.statusReason()).isEqualTo("policy violation");
        assertThat(suspended.statusChangedAt()).isNotNull();

        AdminUserStatusResponse active = service.updateStatus(
            99L,
            40L,
            new AdminUserStatusUpdateRequest("ACTIVE", null)
        );
        assertThat(active.status()).isEqualTo(UserStatus.ACTIVE);
        assertThat(active.statusReason()).isNull();
    }

    @Test
    void sameStatusDoesNotChangeTimestamp() {
        User user = user(41L, "same@example.com", LoginType.LOCAL, UserRole.USER, UserStatus.ACTIVE);
        LocalDateTime original = LocalDateTime.of(2026, 7, 1, 12, 0);
        ReflectionTestUtils.setField(user, "statusChangedAt", original);
        when(userRepository.findByIdForUpdate(41L)).thenReturn(Optional.of(user));

        AdminUserStatusResponse result = service.updateStatus(
            99L,
            41L,
            new AdminUserStatusUpdateRequest("ACTIVE", null)
        );

        assertThat(result.statusChangedAt()).isEqualTo(original);
    }

    @Test
    void statusChangeRejectsMissingReasonWithdrawnValueAndAdminTarget() {
        User member = user(42L, "member@example.com", LoginType.LOCAL, UserRole.USER, UserStatus.ACTIVE);
        User admin = user(99L, "admin@example.com", LoginType.LOCAL, UserRole.ADMIN, UserStatus.ACTIVE);
        when(userRepository.findByIdForUpdate(42L)).thenReturn(Optional.of(member));
        when(userRepository.findByIdForUpdate(99L)).thenReturn(Optional.of(admin));

        assertThatThrownBy(() -> service.updateStatus(
            99L,
            42L,
            new AdminUserStatusUpdateRequest("SUSPENDED", " ")
        )).isInstanceOfSatisfying(AdminApiException.class, error ->
            assertThat(error.getCode()).isEqualTo("SUSPEND_REASON_REQUIRED")
        );
        assertThatThrownBy(() -> service.updateStatus(
            99L,
            42L,
            new AdminUserStatusUpdateRequest("WITHDRAWN", "reason")
        )).isInstanceOfSatisfying(AdminApiException.class, error ->
            assertThat(error.getCode()).isEqualTo("INVALID_USER_STATUS")
        );
        assertThatThrownBy(() -> service.updateStatus(
            99L,
            99L,
            new AdminUserStatusUpdateRequest("SUSPENDED", "reason")
        )).isInstanceOfSatisfying(AdminApiException.class, error ->
            assertThat(error.getCode()).isEqualTo("ADMIN_TARGET_NOT_ALLOWED")
        );
    }

    private User user(
        Long id,
        String email,
        LoginType loginType,
        UserRole role,
        UserStatus status
    ) {
        User user = role == UserRole.ADMIN
            ? User.createAdmin(email, "encoded", "Admin")
            : new User(email, "encoded", "Member", loginType, true, true, false, null, null, null);
        ReflectionTestUtils.setField(user, "id", id);
        ReflectionTestUtils.setField(user, "loginType", loginType);
        ReflectionTestUtils.setField(user, "role", role);
        ReflectionTestUtils.setField(user, "status", status);
        ReflectionTestUtils.setField(user, "createdAt", LocalDateTime.of(2026, 7, 1, 10, 0));
        ReflectionTestUtils.setField(user, "updatedAt", LocalDateTime.of(2026, 7, 2, 10, 0));
        return user;
    }

    private IdCountProjection idCount(Long id, long count) {
        IdCountProjection projection = mock(IdCountProjection.class);
        when(projection.getId()).thenReturn(id);
        when(projection.getCount()).thenReturn(count);
        return projection;
    }

    private UsageStatusCountProjection usageStatusCount(UsageStatus status, long count) {
        UsageStatusCountProjection projection = mock(UsageStatusCountProjection.class);
        when(projection.getStatus()).thenReturn(status);
        when(projection.getCount()).thenReturn(count);
        return projection;
    }
}
