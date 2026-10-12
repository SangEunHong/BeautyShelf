package com.beautyshelf.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.beautyshelf.category.Category;
import com.beautyshelf.category.CategoryRepository;
import com.beautyshelf.product.ProductCreateRequest;
import com.beautyshelf.product.ProductService;
import com.beautyshelf.product.ProductType;
import com.beautyshelf.product.ProductUnit;
import com.beautyshelf.product.ProductUnitRepository;
import com.beautyshelf.product.ProductUnitRequest;
import com.beautyshelf.product.UsageStatus;
import com.beautyshelf.security.JwtTokenProvider;
import com.beautyshelf.user.LoginType;
import com.beautyshelf.user.User;
import com.beautyshelf.user.UserNotificationSetting;
import com.beautyshelf.user.UserNotificationSettingRepository;
import com.beautyshelf.user.UserRepository;
import com.beautyshelf.withdrawal.WithdrawalRequest;
import com.beautyshelf.withdrawal.WithdrawalService;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.annotation.Rollback;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Rollback
@EnabledIfEnvironmentVariable(named = "RUN_MYSQL_NOTIFICATION_INTEGRATION", matches = "true")
class NotificationMySqlIntegrationTest {

    private static final LocalDate BASE_DATE = LocalDate.of(2026, 7, 22);

    @DynamicPropertySource
    static void configureIntegrationOnlyProperties(DynamicPropertyRegistry registry) {
        String databaseUrl = requiredEnvironment("NOTIFICATION_INTEGRATION_DB_URL");
        if (!databaseUrl.contains("/beautyshelf_notification_policy_integration_")) {
            throw new IllegalStateException("NOTIFICATION_INTEGRATION_DB_URL must use a notification policy integration database.");
        }
        registry.add("spring.datasource.url", () -> databaseUrl);
        registry.add("app.jwt.secret", () -> requiredEnvironment("NOTIFICATION_INTEGRATION_JWT_SECRET"));
        registry.add("app.account-withdrawal.hmac-secret", () -> requiredEnvironment("NOTIFICATION_INTEGRATION_HMAC_SECRET"));
        registry.add("app.admin.bootstrap.enabled", () -> "false");
    }

    @Autowired private Flyway flyway;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private NotificationService notificationService;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private ProductService productService;
    @Autowired private ProductUnitRepository productUnitRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private UserNotificationSettingRepository notificationSettingRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private WithdrawalService withdrawalService;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtTokenProvider jwtTokenProvider;
    @Autowired private MockMvc mockMvc;
    @Autowired private EntityManager entityManager;

    private Category category;

    @BeforeEach
    void setUp() {
        category = categoryRepository.saveAndFlush(new Category(null, "Notification Integration", 999));
    }

    @Test
    void temporaryDatabaseHasAllMigrationsAndNotificationUniqueConstraint() {
        assertThat(jdbcTemplate.queryForObject("select database()", String.class))
            .startsWith("beautyshelf_notification_policy_integration_");
        flyway.validate();
        assertThat(flyway.info().applied()).hasSize(36);
        assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("36");

        Long remainingDeadColumns = jdbcTemplate.queryForObject("""
            select count(*) from information_schema.columns
            where table_schema = database()
              and table_name = 'user_notification_settings'
              and column_name in ('expiry_alert_enabled', 'chatbot_alert_enabled')
            """, Long.class);
        assertThat(remainingDeadColumns).isZero();

        Long uniqueColumns = jdbcTemplate.queryForObject("""
            select count(*) from information_schema.statistics
            where table_schema = database()
              and table_name = 'notifications'
              and index_name = 'uk_notifications_unit_type_target_date'
            """, Long.class);
        assertThat(uniqueColumns).isEqualTo(3L);
    }

    @Test
    void generatesD90D60D30D7AndDdayRulesAndSkipsFinishedUnitsWithoutDuplicates() {
        User user = saveUser("scheduler");
        ProductUnit d91 = saveProduct(user, "D91", BASE_DATE.plusDays(91), UsageStatus.UNOPENED, null);
        ProductUnit d90 = saveProduct(user, "D90", BASE_DATE.plusDays(90), UsageStatus.UNOPENED, null);
        ProductUnit d60 = saveProduct(user, "D60", BASE_DATE.plusDays(60), UsageStatus.UNOPENED, null);
        ProductUnit d30 = saveProduct(user, "D30", BASE_DATE.plusDays(30), UsageStatus.UNOPENED, null);
        ProductUnit d7 = saveProduct(user, "D7", BASE_DATE.plusDays(7), UsageStatus.IN_USE, BASE_DATE.minusDays(1));
        ProductUnit dday = saveProduct(user, "DDay", BASE_DATE, UsageStatus.UNOPENED, null);
        ProductUnit expired = saveProduct(user, "Expired", BASE_DATE.minusDays(1), UsageStatus.UNOPENED, null);
        ProductUnit finished = saveProduct(user, "Finished", BASE_DATE.plusDays(30), UsageStatus.FINISHED, null);

        assertThat(notificationService.generateNotificationsForUser(user.getId(), BASE_DATE)).isEqualTo(6);
        entityManager.flush();
        entityManager.clear();

        assertThat(notificationRepository.findByUserIdOrderByReadAscCreatedAtDesc(user.getId()))
            .extracting(Notification::getNotificationType)
            .containsExactlyInAnyOrder(
                NotificationType.D_90,
                NotificationType.D_60,
                NotificationType.D_30,
                NotificationType.D_7,
                NotificationType.D_DAY,
                NotificationType.EXPIRED
            );
        assertThat(notificationRepository.existsByProductUnitIdAndNotificationTypeAndTargetDate(
            d91.getId(), NotificationType.D_90, d91.getExpirationDate()
        )).isFalse();
        assertThat(notificationRepository.existsByProductUnitIdAndNotificationTypeAndTargetDate(
            finished.getId(), NotificationType.D_30, finished.getExpirationDate()
        )).isFalse();
        assertThat(notificationService.generateNotificationsForUser(user.getId(), BASE_DATE)).isZero();
        assertThat(notificationRepository.count()).isEqualTo(6L);
        assertThat(d90.getId()).isNotNull();
        assertThat(d60.getId()).isNotNull();
        assertThat(d30.getId()).isNotNull();
        assertThat(d7.getId()).isNotNull();
        assertThat(dday.getId()).isNotNull();
        assertThat(expired.getId()).isNotNull();
    }

    @Test
    void openAfterExpiryDecisionCanSwitchToExpirationAndOnlyCreatesFutureNotifications() throws Exception {
        User user = saveUser("deadline-decision");
        ProductUnit unit = saveProduct(
            user,
            "Deadline decision",
            BASE_DATE.plusDays(20),
            UsageStatus.IN_USE,
            BASE_DATE.minusMonths(12).minusDays(1)
        );

        assertThat(notificationService.generateNotificationsForUser(user.getId(), BASE_DATE)).isEqualTo(1);
        Notification decision = notificationRepository.findByUserIdOrderByReadAscCreatedAtDesc(user.getId()).getFirst();
        assertThat(decision.getNotificationType()).isEqualTo(NotificationType.OPEN_AFTER_EXPIRY_DECISION);

        mockMvc.perform(patch("/api/notifications/" + decision.getId() + "/usage-deadline")
                .header(HttpHeaders.AUTHORIZATION, bearer(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"policy\":\"EXPIRATION_DATE\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.read").value(true))
            .andExpect(jsonPath("$.data.recommendedUseByDate").value(BASE_DATE.plusDays(20).toString()))
            .andExpect(jsonPath("$.data.effectiveDeadlineBasis").value("EXPIRATION_DATE"))
            .andExpect(jsonPath("$.data.usageDeadlineDecision").value("CONTINUE_UNTIL_EXPIRATION"));

        assertThat(notificationService.generateNotificationsForUser(user.getId(), BASE_DATE.plusDays(13))).isEqualTo(1);
        assertThat(notificationRepository.findByUserIdOrderByReadAscCreatedAtDesc(user.getId()))
            .extracting(Notification::getNotificationType)
            .contains(NotificationType.D_7, NotificationType.OPEN_AFTER_EXPIRY_DECISION)
            .doesNotContain(NotificationType.D_30);
        assertThat(productUnitRepository.findById(unit.getId()).orElseThrow().getUsageDeadlinePolicy().name())
            .isEqualTo("EXPIRATION_DATE");
    }

    @Test
    void notificationApisAreOwnerScopedAndReadUpdatesAreIdempotent() throws Exception {
        User owner = saveUser("owner");
        User other = saveUser("other");
        saveProduct(owner, "Owner", BASE_DATE.plusDays(30), UsageStatus.UNOPENED, null);
        saveProduct(other, "Other", BASE_DATE.plusDays(30), UsageStatus.UNOPENED, null);
        notificationService.generateNotificationsForUser(owner.getId(), BASE_DATE);
        notificationService.generateNotificationsForUser(other.getId(), BASE_DATE);
        entityManager.flush();
        entityManager.clear();

        Notification ownerNotification = notificationRepository.findByUserIdOrderByReadAscCreatedAtDesc(owner.getId()).getFirst();
        Notification otherNotification = notificationRepository.findByUserIdOrderByReadAscCreatedAtDesc(other.getId()).getFirst();

        mockMvc.perform(get("/api/notifications"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.success").value(false));
        mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, bearer(owner)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.length()").value(1))
            .andExpect(jsonPath("$.data[0].id").value(ownerNotification.getId()))
            .andExpect(jsonPath("$.data[0].title").value("Notification Brand Owner\uC758 \uC720\uD1B5\uAE30\uD55C\uAE4C\uC9C0 30\uC77C \uB0A8\uC558\uC2B5\uB2C8\uB2E4."))
            .andExpect(jsonPath("$.data[0].message").value(
                "Notification Brand Owner\uC758 \uC720\uD1B5\uAE30\uD55C\uAE4C\uC9C0 30\uC77C \uB0A8\uC558\uC2B5\uB2C8\uB2E4."
            ));
        mockMvc.perform(patch("/api/notifications/" + otherNotification.getId() + "/read")
                .header(HttpHeaders.AUTHORIZATION, bearer(owner)))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.error.code").value("NOTIFICATION_NOT_FOUND"));
        mockMvc.perform(patch("/api/notifications/" + ownerNotification.getId() + "/read")
                .header(HttpHeaders.AUTHORIZATION, bearer(owner)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.read").value(true));
        mockMvc.perform(patch("/api/notifications/" + ownerNotification.getId() + "/read")
                .header(HttpHeaders.AUTHORIZATION, bearer(owner)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.read").value(true));
        mockMvc.perform(patch("/api/notifications/read-all").header(HttpHeaders.AUTHORIZATION, bearer(owner)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void productUnitProductAndWithdrawalDeleteNotificationsWithoutAffectingOtherUsers() {
        User owner = saveUser("deletion-owner");
        User other = saveUser("deletion-other");
        ProductUnit ownerUnit = saveProduct(owner, "Owner", BASE_DATE.plusDays(30), UsageStatus.UNOPENED, null);
        Long ownerProductId = ownerUnit.getProduct().getId();
        ProductUnit otherUnit = saveProduct(other, "Other", BASE_DATE.plusDays(30), UsageStatus.UNOPENED, null);
        notificationService.generateNotificationsForUser(owner.getId(), BASE_DATE);
        notificationService.generateNotificationsForUser(other.getId(), BASE_DATE);
        entityManager.flush();
        entityManager.clear();

        productService.deleteProductUnit(owner.getId(), ownerUnit.getId());
        entityManager.flush();
        entityManager.clear();
        assertThat(productUnitRepository.existsById(ownerUnit.getId())).isFalse();
        assertCount("products", "id", ownerProductId, 1L);
        assertCount("notifications", "user_id", owner.getId(), 0L);
        assertCount("notifications", "user_id", other.getId(), 1L);

        var productDeletion = productService.createProduct(owner.getId(), new ProductCreateRequest(
            ProductType.NORMAL, "Notification Brand", "Product deletion", null, category.getId(), 2, 12,
            BigDecimal.TEN, null, null,
            java.util.List.of(
                new ProductUnitRequest(BASE_DATE.plusDays(30), UsageStatus.UNOPENED, null, null, null),
                new ProductUnitRequest(BASE_DATE.plusDays(30), UsageStatus.UNOPENED, null, null, null)
            )
        ));
        Long firstDeletionUnitId = productDeletion.units().get(0).id();
        Long secondDeletionUnitId = productDeletion.units().get(1).id();
        Long deletionEventId = jdbcTemplate.queryForObject(
            "select acquisition_event_id from product_units where id = ?", Long.class, firstDeletionUnitId
        );
        assertCount("product_units", "acquisition_event_id", deletionEventId, 2L);
        notificationService.generateNotificationsForUser(owner.getId(), BASE_DATE);
        entityManager.flush();
        entityManager.clear();

        productService.deleteProduct(owner.getId(), productDeletion.id());
        entityManager.flush();
        entityManager.clear();
        assertCount("products", "id", productDeletion.id(), 0L);
        assertCount("product_units", "id", firstDeletionUnitId, 0L);
        assertCount("product_units", "id", secondDeletionUnitId, 0L);
        assertCount("acquisition_events", "id", deletionEventId, 0L);
        assertCount("products", "id", ownerProductId, 1L);
        assertThat(productUnitRepository.existsById(otherUnit.getId())).isTrue();
        assertCount("notifications", "user_id", owner.getId(), 0L);
        assertCount("notifications", "user_id", other.getId(), 1L);

        saveProduct(owner, "Withdrawal", BASE_DATE.plusDays(30), UsageStatus.UNOPENED, null);
        notificationService.generateNotificationsForUser(owner.getId(), BASE_DATE);
        entityManager.flush();
        entityManager.clear();

        withdrawalService.withdraw(owner.getId(), new WithdrawalRequest(
            "notification-password", "\uD0C8\uD1F4\uD569\uB2C8\uB2E4"
        ));
        entityManager.flush();
        entityManager.clear();

        assertThat(userRepository.findById(owner.getId())).isEmpty();
        assertCount("notifications", "user_id", owner.getId(), 0L);
        assertCount("user_notification_settings", "user_id", owner.getId(), 0L);
        assertCount("notifications", "user_id", other.getId(), 1L);
    }

    @Test
    void schedulerSelectionIgnoresExpiredToggleAndRespectsAlertTime() {
        User user = saveUser("settings");
        UserNotificationSetting setting = notificationSettingRepository.saveAndFlush(new UserNotificationSetting(user));
        assertThat(notificationService.findUserIdsByAlertTime(LocalTime.of(7, 0))).contains(user.getId());

        setting.update(LocalTime.of(7, 0), false);
        notificationSettingRepository.saveAndFlush(setting);
        assertThat(notificationService.findUserIdsByAlertTime(LocalTime.of(7, 0))).contains(user.getId());
        setting.update(LocalTime.of(11, 59), false);
        notificationSettingRepository.saveAndFlush(setting);
        assertThat(notificationService.findUserIdsByAlertTime(LocalTime.of(7, 0))).doesNotContain(user.getId());
        assertThat(notificationService.findUserIdsByAlertTime(LocalTime.of(11, 59))).contains(user.getId());
    }

    private User saveUser(String suffix) {
        return userRepository.saveAndFlush(new User(
            "notification-it-" + suffix + "@example.com",
            passwordEncoder.encode("notification-password"),
            "Notification " + suffix,
            LoginType.LOCAL
        ));
    }

    private ProductUnit saveProduct(User user, String name, LocalDate expirationDate, UsageStatus usageStatus, LocalDate openedDate) {
        UsageStatus initialStatus = usageStatus == UsageStatus.FINISHED || usageStatus == UsageStatus.DISCARDED
            ? UsageStatus.UNOPENED : usageStatus;
        var created = productService.createProduct(user.getId(), new ProductCreateRequest(
            ProductType.NORMAL, "Notification Brand", name, null, category.getId(), 1, 12,
            BigDecimal.TEN, null, null,
            java.util.List.of(new ProductUnitRequest(expirationDate, initialStatus, openedDate, null, null))
        ));
        ProductUnit unit = productUnitRepository.findById(created.units().getFirst().id()).orElseThrow();
        if (usageStatus == UsageStatus.FINISHED) {
            unit.finish();
            productUnitRepository.saveAndFlush(unit);
        } else if (usageStatus == UsageStatus.DISCARDED) {
            unit.discard();
            productUnitRepository.saveAndFlush(unit);
        }
        return unit;
    }

    private void assertCount(String table, String column, Long id, long expected) {
        Long count = jdbcTemplate.queryForObject(
            "select count(*) from " + table + " where " + column + " = ?", Long.class, id
        );
        assertThat(count).isEqualTo(expected);
    }

    private String bearer(User user) {
        return "Bearer " + jwtTokenProvider.createToken(user.getId(), user.getEmail(), user.getAuthVersion());
    }

    private static String requiredEnvironment(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(name + " must be configured for the MySQL integration test.");
        }
        return value;
    }
}
