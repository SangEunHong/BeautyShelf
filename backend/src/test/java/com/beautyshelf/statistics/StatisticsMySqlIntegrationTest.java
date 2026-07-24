package com.beautyshelf.statistics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;

import com.beautyshelf.product.ProductDetailResponse;
import com.beautyshelf.product.ProductService;
import com.beautyshelf.product.ProductUnitResponse;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.List;
import java.util.regex.Pattern;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest
@EnabledIfEnvironmentVariable(named = "RUN_MYSQL_STATISTICS_INTEGRATION", matches = "true")
class StatisticsMySqlIntegrationTest {

    private static final String DATABASE_PREFIX = "beautyshelf_repurchase_scroll_fix_";

    @DynamicPropertySource
    static void configureIntegrationOnlyProperties(DynamicPropertyRegistry registry) {
        String databaseUrl = requiredEnvironment("STATISTICS_INTEGRATION_DB_URL");
        String username = requiredEnvironment("STATISTICS_INTEGRATION_DB_USERNAME");
        String password = requiredEnvironment("STATISTICS_INTEGRATION_DB_PASSWORD");
        String databaseName = databaseName(databaseUrl);
        if (!databaseName.startsWith(DATABASE_PREFIX)) {
            throw new IllegalStateException("STATISTICS_INTEGRATION_DB_URL must target a usage statistics integration database.");
        }
        createDatabaseIfNeeded(databaseUrl, databaseName, username, password);

        registry.add("spring.datasource.url", () -> databaseUrl);
        registry.add("spring.datasource.username", () -> username);
        registry.add("spring.datasource.password", () -> password);
        registry.add("app.jwt.secret", () -> "statistics-integration-jwt-secret");
        registry.add("app.account-withdrawal.hmac-secret", () -> "statistics-integration-hmac-secret");
        registry.add("app.admin.bootstrap.enabled", () -> "false");
    }

    @Autowired private Flyway flyway;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private ProductService productService;
    @Autowired private StatisticsService statisticsService;

    @Test
    void aggregatesCurrentOwnershipAndUsageResultsInTheTemporaryMysqlDatabase() {
        assertThat(jdbcTemplate.queryForObject("select database()", String.class)).startsWith(DATABASE_PREFIX);
        assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("21");

        Long userId = insertAndGetId(
            "insert into users (email, password, nickname, login_type, role, status) values (?, ?, ?, ?, ?, ?)",
            "statistics@example.com", "password", "statistics", "LOCAL", "USER", "ACTIVE"
        );
        Long finishedProductId = insertAndGetId(
            "insert into products (user_id, category_id, product_type, brand, product_name) values (?, ?, ?, ?, ?)",
            userId, 1L, "NORMAL", "Result brand", "Finished product"
        );
        Long discardedProductId = insertAndGetId(
            "insert into products (user_id, category_id, product_type, brand, product_name) values (?, ?, ?, ?, ?)",
            userId, 2L, "NORMAL", "Result brand", "Discarded product"
        );
        Long currentProductId = insertAndGetId(
            "insert into products (user_id, category_id, product_type, brand, product_name) values (?, ?, ?, ?, ?)",
            userId, 1L, "NORMAL", "Owned brand", "Owned product"
        );

        Long finishedEventId = insertEvent(finishedProductId, "LEGACY", false);
        Long additionalEventId = insertEvent(finishedProductId, "ADDITIONAL", true);
        Long discardedEventId = insertEvent(discardedProductId, "LEGACY", false);
        Long currentEventId = insertEvent(currentProductId, "ADDITIONAL", true);
        insertEvent(discardedProductId, "ADDITIONAL", true);

        Long finishedUnitId = insertUnit(finishedProductId, finishedEventId, "FINISHED");
        insertUnit(finishedProductId, finishedEventId, "FINISHED");
        insertUnit(finishedProductId, additionalEventId, "UNOPENED");
        Long discardedUnitId = insertUnit(discardedProductId, discardedEventId, "DISCARDED");
        insertUnit(currentProductId, currentEventId, "UNOPENED");
        insertUnit(currentProductId, currentEventId, "IN_USE");

        ProductDetailResponse currentProduct = productService.getProduct(userId, currentProductId);
        assertThat(currentProduct.isRepurchaseProduct()).isTrue();
        assertThat(currentProduct.units())
            .extracting(ProductUnitResponse::isExplicitRepurchase)
            .containsOnly(true);

        jdbcTemplate.update(
            "insert into product_status_logs (product_unit_id, user_id, from_status, to_status, changed_at) values (?, ?, ?, ?, ?)",
            finishedUnitId, userId, "IN_USE", "FINISHED", "2026-05-15 10:00:00"
        );
        jdbcTemplate.update(
            "insert into product_status_logs (product_unit_id, user_id, from_status, to_status, changed_at) values (?, ?, ?, ?, ?)",
            discardedUnitId, userId, "UNOPENED", "DISCARDED", "2026-06-11 10:00:00"
        );

        StatisticsSummaryResponse summary = statisticsService.getSummary(userId);
        assertThat(summary.finishedUnitCount()).isEqualTo(2);
        assertThat(summary.discardedUnitCount()).isEqualTo(1);
        assertThat(summary.repurchasedProductCount()).isEqualTo(2);
        assertThat(statisticsService.getProductUsageResults(userId))
            .filteredOn(ProductUsageResultResponse::isRepurchaseProduct)
            .extracting(ProductUsageResultResponse::finishedCount, ProductUsageResultResponse::usageRate)
            .containsExactlyInAnyOrder(tuple(2L, 100.0), tuple(0L, null));

        List<MonthlyUsageResultResponse> monthly = statisticsService.getMonthlyUsageResults(userId);
        assertThat(monthly).filteredOn(item -> item.month().equals("2026-05"))
            .extracting(MonthlyUsageResultResponse::finishedCount, MonthlyUsageResultResponse::discardedCount)
            .containsExactly(tuple(1L, 0L));
        assertThat(monthly).filteredOn(item -> item.month().equals("2026-06"))
            .extracting(MonthlyUsageResultResponse::finishedCount, MonthlyUsageResultResponse::discardedCount)
            .containsExactly(tuple(0L, 1L));

        List<CategoryUsageResultResponse> categories = statisticsService.getCategoryUsageResults(userId);
        assertThat(categories).extracting(
            CategoryUsageResultResponse::finishedCount,
            CategoryUsageResultResponse::discardedCount
        ).containsExactlyInAnyOrder(tuple(2L, 0L), tuple(0L, 1L));
        assertThat(statisticsService.getCategoryStatistics(userId))
            .extracting(CategoryStatisticsResponse::unitCount)
            .containsExactly(3L);
    }

    private Long insertEvent(Long productId, String type, boolean countsAsRepurchase) {
        return insertAndGetId(
            "insert into acquisition_events (product_id, event_type, counts_as_repurchase) values (?, ?, ?)",
            productId,
            type,
            countsAsRepurchase
        );
    }

    private Long insertUnit(Long productId, Long acquisitionEventId, String status) {
        return insertAndGetId(
            """
                insert into product_units (
                    product_id, acquisition_event_id, expiration_date, registered_date, usage_status, usage_deadline_policy
                ) values (?, ?, ?, ?, ?, ?)
                """,
            productId, acquisitionEventId, "2027-12-31", "2026-07-24", status, "RECOMMENDED_DATE"
        );
    }

    private Long insertAndGetId(String sql, Object... arguments) {
        jdbcTemplate.update(sql, arguments);
        return jdbcTemplate.queryForObject("select last_insert_id()", Long.class);
    }

    private static String requiredEnvironment(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(name + " is required for MySQL integration tests.");
        }
        return value;
    }

    private static String databaseName(String databaseUrl) {
        int pathStart = databaseUrl.indexOf('/', "jdbc:mysql://".length());
        int queryStart = databaseUrl.indexOf('?', pathStart);
        if (pathStart < 0 || pathStart + 1 == queryStart) {
            throw new IllegalStateException("Invalid MySQL integration database URL.");
        }
        return databaseUrl.substring(pathStart + 1, queryStart < 0 ? databaseUrl.length() : queryStart);
    }

    private static void createDatabaseIfNeeded(String databaseUrl, String databaseName, String username, String password) {
        String serverUrl = databaseUrl.replaceFirst("/" + Pattern.quote(databaseName) + "(?:\\?.*)?$", "/");
        try (Connection connection = DriverManager.getConnection(serverUrl, username, password);
             Statement statement = connection.createStatement()) {
            statement.execute("create database if not exists `" + databaseName + "` character set utf8mb4 collate utf8mb4_unicode_ci");
        } catch (Exception exception) {
            throw new IllegalStateException("Could not create the temporary statistics integration database.", exception);
        }
    }
}
