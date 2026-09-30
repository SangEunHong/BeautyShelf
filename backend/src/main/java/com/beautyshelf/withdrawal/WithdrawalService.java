package com.beautyshelf.withdrawal;

import com.beautyshelf.auth.email.EmailVerificationCodeRepository;
import com.beautyshelf.auth.recovery.PasswordResetTokenRepository;
import com.beautyshelf.chatbot.ChatbotConnectionCodeRepository;
import com.beautyshelf.chatbot.ChatbotConversationLogRepository;
import com.beautyshelf.chatbot.KakaoChatbotUserRepository;
import com.beautyshelf.notification.NotificationRepository;
import com.beautyshelf.notification.NotificationDeliveryLogRepository;
import com.beautyshelf.product.ProductRepository;
import com.beautyshelf.product.ProductStatusLogRepository;
import com.beautyshelf.security.AccountStatusPolicy;
import com.beautyshelf.social.SocialAccount;
import com.beautyshelf.social.SocialAccountRepository;
import com.beautyshelf.social.SocialProvider;
import com.beautyshelf.user.LoginType;
import com.beautyshelf.user.User;
import com.beautyshelf.user.UserNotificationSettingRepository;
import com.beautyshelf.user.UserRepository;
import com.beautyshelf.user.UserRole;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.EntityManager;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class WithdrawalService {

    private static final String CONFIRMATION = "탈퇴합니다";

    private final UserRepository userRepository;
    private final SocialAccountRepository socialAccountRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationDeliveryLogRepository notificationDeliveryLogRepository;
    private final ProductStatusLogRepository productStatusLogRepository;
    private final ProductRepository productRepository;
    private final ChatbotConversationLogRepository chatbotConversationLogRepository;
    private final ChatbotConnectionCodeRepository chatbotConnectionCodeRepository;
    private final KakaoChatbotUserRepository kakaoChatbotUserRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final EmailVerificationCodeRepository emailVerificationCodeRepository;
    private final UserNotificationSettingRepository notificationSettingRepository;
    private final AccountRejoinCooldownService cooldownService;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final EntityManager entityManager;

    @Autowired
    public WithdrawalService(
        UserRepository userRepository,
        SocialAccountRepository socialAccountRepository,
        NotificationRepository notificationRepository,
        NotificationDeliveryLogRepository notificationDeliveryLogRepository,
        ProductStatusLogRepository productStatusLogRepository,
        ProductRepository productRepository,
        ChatbotConversationLogRepository chatbotConversationLogRepository,
        ChatbotConnectionCodeRepository chatbotConnectionCodeRepository,
        KakaoChatbotUserRepository kakaoChatbotUserRepository,
        PasswordResetTokenRepository passwordResetTokenRepository,
        EmailVerificationCodeRepository emailVerificationCodeRepository,
        UserNotificationSettingRepository notificationSettingRepository,
        AccountRejoinCooldownService cooldownService,
        PasswordEncoder passwordEncoder,
        Clock clock,
        EntityManager entityManager
    ) {
        this.userRepository = userRepository;
        this.socialAccountRepository = socialAccountRepository;
        this.notificationRepository = notificationRepository;
        this.notificationDeliveryLogRepository = notificationDeliveryLogRepository;
        this.productStatusLogRepository = productStatusLogRepository;
        this.productRepository = productRepository;
        this.chatbotConversationLogRepository = chatbotConversationLogRepository;
        this.chatbotConnectionCodeRepository = chatbotConnectionCodeRepository;
        this.kakaoChatbotUserRepository = kakaoChatbotUserRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.emailVerificationCodeRepository = emailVerificationCodeRepository;
        this.notificationSettingRepository = notificationSettingRepository;
        this.cooldownService = cooldownService;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.entityManager = entityManager;
    }

    public WithdrawalService(
        UserRepository userRepository,
        SocialAccountRepository socialAccountRepository,
        NotificationRepository notificationRepository,
        ProductStatusLogRepository productStatusLogRepository,
        ProductRepository productRepository,
        ChatbotConversationLogRepository chatbotConversationLogRepository,
        ChatbotConnectionCodeRepository chatbotConnectionCodeRepository,
        KakaoChatbotUserRepository kakaoChatbotUserRepository,
        PasswordResetTokenRepository passwordResetTokenRepository,
        EmailVerificationCodeRepository emailVerificationCodeRepository,
        UserNotificationSettingRepository notificationSettingRepository,
        AccountRejoinCooldownService cooldownService,
        PasswordEncoder passwordEncoder,
        Clock clock,
        EntityManager entityManager
    ) {
        this(userRepository, socialAccountRepository, notificationRepository, null, productStatusLogRepository,
            productRepository, chatbotConversationLogRepository, chatbotConnectionCodeRepository,
            kakaoChatbotUserRepository, passwordResetTokenRepository, emailVerificationCodeRepository,
            notificationSettingRepository, cooldownService, passwordEncoder, clock, entityManager);
    }

    @Transactional(readOnly = true)
    public Optional<String> kakaoProviderIdForWithdrawal(Long userId, WithdrawalRequest request) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new IllegalArgumentException("Authenticated user was not found."));
        validateWithdrawal(user, request);
        List<SocialAccount> socialAccounts = socialAccountRepository.findAllByUserId(userId);
        verifyIdentity(user, socialAccounts, request.currentPassword());
        return socialAccounts.stream()
            .filter(account -> account.getProvider() == SocialProvider.KAKAO)
            .map(SocialAccount::getProviderUserId)
            .findFirst();
    }

    @Transactional
    public void withdraw(Long userId, WithdrawalRequest request) {
        User user = userRepository.findByIdForUpdate(userId)
            .orElseThrow(() -> new IllegalArgumentException("Authenticated user was not found."));
        validateWithdrawal(user, request);

        List<SocialAccount> socialAccounts = socialAccountRepository.findAllByUserId(userId);
        verifyIdentity(user, socialAccounts, request.currentPassword());

        LocalDateTime now = LocalDateTime.now(clock);
        String normalizedEmail = user.getEmail().trim().toLowerCase(java.util.Locale.ROOT);
        cooldownService.createCooldownForEmail(normalizedEmail, now);
        socialAccounts.stream()
            .filter(account -> account.getProvider() == SocialProvider.KAKAO)
            .map(SocialAccount::getProviderUserId)
            .forEach(providerUserId -> cooldownService.createCooldownForKakaoProviderId(providerUserId, now));

        chatbotConversationLogRepository.deleteByUserId(userId);
        chatbotConnectionCodeRepository.deleteByUserId(userId);
        kakaoChatbotUserRepository.deleteByUserId(userId);
        notificationRepository.deleteByUserId(userId);
        if (notificationDeliveryLogRepository != null) {
            notificationDeliveryLogRepository.deleteByUserId(userId);
        }
        productStatusLogRepository.deleteByUserId(userId);
        entityManager.flush();
        productRepository.deleteAllByUserId(userId);
        passwordResetTokenRepository.deleteByUserId(userId);
        emailVerificationCodeRepository.deleteByEmail(normalizedEmail);
        notificationSettingRepository.deleteByUserId(userId);
        socialAccountRepository.deleteByUserId(userId);
        entityManager.flush();
        userRepository.delete(user);
    }

    private void validateWithdrawal(User user, WithdrawalRequest request) {
        AccountStatusPolicy.requireActive(user);
        if (user.getRole() == UserRole.ADMIN) {
            throw new AdminWithdrawalNotAllowedException();
        }
        if (!CONFIRMATION.equals(request.confirmation())) {
            throw new WithdrawalConfirmationMismatchException();
        }
    }

    private void verifyIdentity(User user, List<SocialAccount> socialAccounts, String currentPassword) {
        boolean hasKakaoConnection = socialAccounts.stream()
            .anyMatch(account -> account.getProvider() == SocialProvider.KAKAO);
        boolean hasUsableLocalPassword = user.getLoginType() == LoginType.LOCAL && StringUtils.hasText(user.getPassword());

        if (hasUsableLocalPassword) {
            if (!StringUtils.hasText(currentPassword) || !passwordEncoder.matches(currentPassword, user.getPassword())) {
                throw new WithdrawalPasswordMismatchException();
            }
            return;
        }

        if (!hasKakaoConnection) {
            throw new WithdrawalPasswordMismatchException();
        }
    }
}
