package com.beautyshelf.withdrawal;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.beautyshelf.auth.email.EmailVerificationCodeRepository;
import com.beautyshelf.auth.recovery.PasswordResetTokenRepository;
import com.beautyshelf.chatbot.ChatbotConnectionCodeRepository;
import com.beautyshelf.chatbot.ChatbotConversationLogRepository;
import com.beautyshelf.chatbot.KakaoChatbotUserRepository;
import com.beautyshelf.notification.NotificationRepository;
import com.beautyshelf.product.ProductRepository;
import com.beautyshelf.product.ProductStatusLogRepository;
import com.beautyshelf.social.SocialAccount;
import com.beautyshelf.social.SocialAccountRepository;
import com.beautyshelf.social.SocialProvider;
import com.beautyshelf.user.LoginType;
import com.beautyshelf.user.User;
import com.beautyshelf.user.UserNotificationSettingRepository;
import com.beautyshelf.user.UserRepository;
import com.beautyshelf.user.UserRole;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import jakarta.persistence.EntityManager;

class WithdrawalServiceTest {
    private final UserRepository userRepository = mock(UserRepository.class);
    private final SocialAccountRepository socialAccountRepository = mock(SocialAccountRepository.class);
    private final NotificationRepository notificationRepository = mock(NotificationRepository.class);
    private final ProductStatusLogRepository productStatusLogRepository = mock(ProductStatusLogRepository.class);
    private final ProductRepository productRepository = mock(ProductRepository.class);
    private final ChatbotConversationLogRepository conversationLogRepository = mock(ChatbotConversationLogRepository.class);
    private final ChatbotConnectionCodeRepository connectionCodeRepository = mock(ChatbotConnectionCodeRepository.class);
    private final KakaoChatbotUserRepository chatbotUserRepository = mock(KakaoChatbotUserRepository.class);
    private final PasswordResetTokenRepository passwordResetTokenRepository = mock(PasswordResetTokenRepository.class);
    private final EmailVerificationCodeRepository emailVerificationCodeRepository = mock(EmailVerificationCodeRepository.class);
    private final UserNotificationSettingRepository notificationSettingRepository = mock(UserNotificationSettingRepository.class);
    private final AccountRejoinCooldownService cooldownService = mock(AccountRejoinCooldownService.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final EntityManager entityManager = mock(EntityManager.class);
    private final WithdrawalService service = new WithdrawalService(userRepository, socialAccountRepository, notificationRepository, productStatusLogRepository, productRepository, conversationLogRepository, connectionCodeRepository, chatbotUserRepository, passwordResetTokenRepository, emailVerificationCodeRepository, notificationSettingRepository, cooldownService, passwordEncoder, Clock.fixed(Instant.parse("2026-07-21T00:00:00Z"), ZoneId.of("Asia/Seoul")), entityManager);

    @Test
    void localUserWithdrawalDeletesAllUserBoundRowsAfterVerification() {
        User user = user(1L, LoginType.LOCAL);
        SocialAccount kakao = new SocialAccount(user, SocialProvider.KAKAO, "provider-1", "person@example.com");
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(user));
        when(socialAccountRepository.findAllByUserId(1L)).thenReturn(List.of(kakao));
        when(passwordEncoder.matches("correct!", "encoded")).thenReturn(true);
        service.withdraw(1L, new WithdrawalRequest("correct!", "탈퇴합니다"));
        verify(cooldownService).createCooldownForEmail(any(), any());
        verify(cooldownService).createCooldownForKakaoProviderId(eq("provider-1"), any());
        verify(conversationLogRepository).deleteByUserId(1L);
        verify(notificationRepository).deleteByUserId(1L);
        verify(productStatusLogRepository).deleteByUserId(1L);
        verify(productRepository).deleteAllByUserId(1L);
        verify(emailVerificationCodeRepository).deleteByEmail("person@example.com");
        verify(socialAccountRepository).deleteByUserId(1L);
        verify(userRepository).delete(user);
    }

    @Test
    void confirmationMismatchChangesNothing() {
        User user = user(1L, LoginType.LOCAL);
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(user));
        assertThatThrownBy(() -> service.withdraw(1L, new WithdrawalRequest("correct!", "no"))).isInstanceOf(WithdrawalConfirmationMismatchException.class);
        verify(cooldownService, never()).createCooldownForEmail(any(), any());
        verify(userRepository, never()).delete(any());
    }

    @Test
    void wrongLocalPasswordChangesNothing() {
        User user = user(1L, LoginType.LOCAL);
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(user));
        when(socialAccountRepository.findAllByUserId(1L)).thenReturn(List.of());
        when(passwordEncoder.matches("wrong", "encoded")).thenReturn(false);
        assertThatThrownBy(() -> service.withdraw(1L, new WithdrawalRequest("wrong", "탈퇴합니다"))).isInstanceOf(WithdrawalPasswordMismatchException.class);
        verify(userRepository, never()).delete(any());
    }

    @Test
    void kakaoOnlyUserDoesNotRequireLocalPassword() {
        User user = user(1L, LoginType.KAKAO);
        SocialAccount kakao = new SocialAccount(user, SocialProvider.KAKAO, "provider-2", "person@example.com");
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(user));
        when(socialAccountRepository.findAllByUserId(1L)).thenReturn(List.of(kakao));
        service.withdraw(1L, new WithdrawalRequest(null, "탈퇴합니다"));
        verify(passwordEncoder, never()).matches(any(), any());
        verify(userRepository).delete(user);
    }

    @Test
    void preflightReturnsKakaoIdStoredOnSocialAccountWithoutDeletingUser() {
        User user = user(1L, LoginType.KAKAO);
        SocialAccount kakao = new SocialAccount(user, SocialProvider.KAKAO, "123456789", "person@example.com");
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(socialAccountRepository.findAllByUserId(1L)).thenReturn(List.of(kakao));

        assertThat(service.kakaoProviderIdForWithdrawal(1L, new WithdrawalRequest(null, "탈퇴합니다")))
            .contains("123456789");

        verify(userRepository, never()).delete(any());
    }

    @Test
    void preflightRejectsWrongPasswordBeforeKakaoUnlink() {
        User user = user(1L, LoginType.LOCAL);
        SocialAccount kakao = new SocialAccount(user, SocialProvider.KAKAO, "123456789", "person@example.com");
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(socialAccountRepository.findAllByUserId(1L)).thenReturn(List.of(kakao));

        assertThatThrownBy(() -> service.kakaoProviderIdForWithdrawal(1L, new WithdrawalRequest("wrong", "탈퇴합니다")))
            .isInstanceOf(WithdrawalPasswordMismatchException.class);
        verify(userRepository, never()).delete(any());
    }

    @Test
    void adminCannotWithdraw() {
        User user = user(1L, LoginType.LOCAL);
        ReflectionTestUtils.setField(user, "role", UserRole.ADMIN);
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(user));
        assertThatThrownBy(() -> service.withdraw(1L, new WithdrawalRequest("correct!", "탈퇴합니다"))).isInstanceOf(AdminWithdrawalNotAllowedException.class);
        verify(userRepository, never()).delete(any());
    }

    private User user(Long id, LoginType loginType) {
        User user = new User("person@example.com", "encoded", "Person", loginType);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
