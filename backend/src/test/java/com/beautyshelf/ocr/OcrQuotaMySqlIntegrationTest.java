package com.beautyshelf.ocr;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.beautyshelf.user.LoginType;
import com.beautyshelf.user.User;
import com.beautyshelf.user.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.mock.web.MockMultipartFile;

@SpringBootTest(classes = OcrQuotaMySqlIntegrationTest.TestApplication.class)
@EnabledIfEnvironmentVariable(named = "RUN_MYSQL_OCR_INTEGRATION", matches = "true")
class OcrQuotaMySqlIntegrationTest {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 9, 30, 15, 0);
    @Autowired private OcrQuotaLockRepository lockRepository;
    @Autowired private OcrUsageLogRepository usageRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private Flyway flyway;
    @Autowired private Clock clock;
    @Autowired private OcrQuotaReservationService springReservationService;

    @DynamicPropertySource
    static void configureMySql(DynamicPropertyRegistry registry) {
        String url = required("OCR_INTEGRATION_DB_URL");
        if (!url.matches("^jdbc:mysql://(?:localhost|127\\.0\\.0\\.1):3306/beautyshelf_ocr_quota_integration_[a-z0-9]+(?:\\?.*)?$")) {
            throw new IllegalStateException("OCR integration requires a dedicated local MySQL database.");
        }
        registry.add("spring.datasource.url", () -> url);
        registry.add("spring.datasource.username", () -> required("OCR_INTEGRATION_DB_USERNAME"));
        registry.add("spring.datasource.password", () -> required("OCR_INTEGRATION_DB_PASSWORD"));
        registry.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
        registry.add("spring.flyway.enabled", () -> "true");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
    }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(name + " is required for OCR MySQL integration.");
        }
        return value;
    }

    @BeforeEach
    void reset() {
        assertThat(jdbc.queryForObject("select database()", String.class))
            .startsWith("beautyshelf_ocr_quota_integration_");
        jdbc.update("delete from ocr_usage_logs");
        jdbc.update("delete from users where email like 'ocr-quota-test-%@example.com'");
    }

    @Test
    void freshMigrationsAndHibernateValidateIncludeTheLockRow() {
        assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("32");
        assertThat(jdbc.queryForObject("select count(*) from ocr_quota_lock where id = 1", Long.class))
            .isEqualTo(1L);
        boolean lockRowExists = new TransactionTemplate(transactionManager).execute(
            status -> lockRepository.lockForReservation().isPresent());
        assertThat(lockRowExists).isTrue();
    }

    @Test
    void serviceDailyBoundaryAllowsOnlyOneOfTwoInstances() throws Exception {
        User user = user("service-daily-user");
        User other = user("service-daily-other");
        seed(other, NOW.minusHours(1));
        assertBoundary(user.getId(), 3, 40, 2, 1500, "OCR_GLOBAL_DAILY_LIMIT_EXCEEDED");
    }

    @Test
    void userDailyBoundaryAllowsOnlyOneOfTwoInstances() throws Exception {
        User user = user("user-daily");
        seed(user, NOW.minusHours(1));
        assertBoundary(user.getId(), 3, 2, 200, 1500, "OCR_DAILY_LIMIT_EXCEEDED");
    }

    @Test
    void minuteBoundaryAllowsOnlyOneOfTwoInstances() throws Exception {
        User user = user("user-minute");
        seed(user, NOW.minusSeconds(30));
        assertBoundary(user.getId(), 2, 40, 200, 1500, "OCR_RATE_LIMIT_EXCEEDED");
    }

    @Test
    void serviceMonthlyBoundaryAllowsOnlyOneOfTwoInstances() throws Exception {
        User user = user("service-monthly-user");
        User other = user("service-monthly-other");
        seed(other, NOW.minusDays(1));
        assertBoundary(user.getId(), 3, 40, 200, 2, "OCR_GLOBAL_MONTHLY_LIMIT_EXCEEDED");
    }

    @Test
    void enoughQuotaAllowsBothInstancesAndOtherUsersRemainIndependent() throws Exception {
        User first = user("available-first");
        User second = user("available-second");
        OcrQuotaReservationService a = service(3, 40, 200, 1500);
        OcrQuotaReservationService b = service(3, 40, 200, 1500);
        List<Object> outcomes = race(a, b, first.getId(), second.getId());
        assertThat(outcomes).allMatch(OcrUsageLog.class::isInstance);
        assertThat(jdbc.queryForObject("select count(*) from ocr_usage_logs", Long.class)).isEqualTo(2L);
    }

    @Test
    void visionRunsAfterReservationCommitWithoutHoldingQuotaLock() throws Exception {
        User first = user("vision-first");
        User second = user("vision-second");
        GoogleVisionOcrClient vision = mock(GoogleVisionOcrClient.class);
        CountDownLatch visionStarted = new CountDownLatch(1);
        CountDownLatch finishVision = new CountDownLatch(1);
        AtomicBoolean concurrentReservationCompleted = new AtomicBoolean();
        when(vision.extractText(any())).thenAnswer(invocation -> {
            visionStarted.countDown();
            assertThat(finishVision.await(5, TimeUnit.SECONDS)).isTrue();
            return "HERA";
        });
        ProductOcrService ocr = new ProductOcrService(
            vision, new ProductOcrParser(), springReservationService, usageRepository);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var analysis = executor.submit(() -> ocr.analyze(first.getId(), validPng()));
            assertThat(visionStarted.await(5, TimeUnit.SECONDS)).isTrue();
            var secondReservation = executor.submit(() -> {
                springReservationService.reserve(second.getId());
                concurrentReservationCompleted.set(true);
            });
            secondReservation.get(3, TimeUnit.SECONDS);
            assertThat(concurrentReservationCompleted).isTrue();
            assertThat(jdbc.queryForObject("select count(*) from ocr_usage_logs", Long.class)).isEqualTo(2L);
            finishVision.countDown();
            analysis.get(5, TimeUnit.SECONDS);
        } finally {
            finishVision.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void secondInstanceWaitsForFirstReservationCommitBeforeCounting() throws Exception {
        User user = user("lock-wait");
        OcrQuotaReservationService firstService = service(1, 40, 200, 1500);
        OcrQuotaReservationService secondService = service(1, 40, 200, 1500);
        CountDownLatch firstReserved = new CountDownLatch(1);
        CountDownLatch releaseFirst = new CountDownLatch(1);
        CountDownLatch secondStarted = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var first = executor.submit(() -> new TransactionTemplate(transactionManager).execute(status -> {
                OcrUsageLog pending = firstService.reserve(user.getId());
                firstReserved.countDown();
                try {
                    if (!releaseFirst.await(5, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Timed out waiting to commit reservation");
                    }
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(exception);
                }
                return pending;
            }));
            assertThat(firstReserved.await(5, TimeUnit.SECONDS)).isTrue();
            var second = executor.submit(() -> {
                secondStarted.countDown();
                return new TransactionTemplate(transactionManager).execute(
                    status -> secondService.reserve(user.getId()));
            });
            assertThat(secondStarted.await(5, TimeUnit.SECONDS)).isTrue();
            assertThatThrownBy(() -> second.get(250, TimeUnit.MILLISECONDS))
                .isInstanceOf(TimeoutException.class);
            releaseFirst.countDown();
            first.get(5, TimeUnit.SECONDS);
            assertThatThrownBy(() -> second.get(5, TimeUnit.SECONDS))
                .hasCauseInstanceOf(ProductOcrException.class);
            assertThat(jdbc.queryForObject("select count(*) from ocr_usage_logs", Long.class)).isEqualTo(1L);
        } finally {
            releaseFirst.countDown();
            executor.shutdownNow();
        }
    }

    private void assertBoundary(Long userId, int minute, int userDaily, int daily, int monthly,
                                String expectedCode) throws Exception {
        OcrQuotaReservationService a = service(minute, userDaily, daily, monthly);
        OcrQuotaReservationService b = service(minute, userDaily, daily, monthly);
        List<Object> outcomes = race(a, b, userId, userId);
        assertThat(outcomes).filteredOn(OcrUsageLog.class::isInstance).hasSize(1);
        assertThat(outcomes).filteredOn(ProductOcrException.class::isInstance)
            .singleElement().satisfies(value ->
                assertThat(((ProductOcrException) value).getCode()).isEqualTo(expectedCode));
        assertThat(jdbc.queryForObject("select count(*) from ocr_usage_logs", Long.class)).isEqualTo(2L);
        assertThat(jdbc.queryForObject("select count(*) from ocr_usage_logs where success = false and failure_code is null", Long.class))
            .isEqualTo(2L);
    }

    private List<Object> race(OcrQuotaReservationService a, OcrQuotaReservationService b,
                              Long firstUserId, Long secondUserId) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var first = executor.submit(() -> reserveAfter(start, a, firstUserId));
            var second = executor.submit(() -> reserveAfter(start, b, secondUserId));
            start.countDown();
            return List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS));
        } finally {
            executor.shutdownNow();
        }
    }

    private Object reserveAfter(CountDownLatch start, OcrQuotaReservationService service, Long userId)
        throws InterruptedException {
        start.await();
        try {
            return new TransactionTemplate(transactionManager).execute(status -> service.reserve(userId));
        } catch (ProductOcrException exception) {
            return exception;
        }
    }

    private OcrQuotaReservationService service(int minute, int userDaily, int daily, int monthly) {
        return new OcrQuotaReservationService(lockRepository, usageRepository, userRepository,
            clock, minute, userDaily, daily, monthly);
    }

    private User user(String suffix) {
        return userRepository.saveAndFlush(new User(
            "ocr-quota-test-" + suffix + "@example.com", "test-hash", suffix, LoginType.LOCAL));
    }

    private void seed(User user, LocalDateTime createdAt) {
        jdbc.update("insert into ocr_usage_logs (user_id, provider, success, detected_field_count, duration_ms, failure_code, created_at) values (?, 'GOOGLE_VISION', false, 0, 0, null, ?)",
            user.getId(), createdAt);
    }

    private MockMultipartFile validPng() {
        return new MockMultipartFile("image", "qa.png", "image/png",
            new byte[]{(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10});
    }

    @Configuration
    @EnableAutoConfiguration
    @EntityScan(basePackageClasses = {OcrUsageLog.class, User.class})
    @EnableJpaRepositories(basePackageClasses = {OcrUsageLogRepository.class, UserRepository.class})
    @Import(OcrQuotaReservationService.class)
    static class TestApplication {
        @Bean Clock clock() {
            return Clock.fixed(Instant.parse("2026-09-30T06:00:00Z"), ZoneId.of("Asia/Seoul"));
        }
    }
}
