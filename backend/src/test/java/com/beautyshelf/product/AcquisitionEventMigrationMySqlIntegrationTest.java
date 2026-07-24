package com.beautyshelf.product;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.regex.Pattern;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

@EnabledIfEnvironmentVariable(named = "RUN_MYSQL_ACQUISITION_EVENT_INTEGRATION", matches = "true")
class AcquisitionEventMigrationMySqlIntegrationTest {

    private static final String DATABASE_PREFIX = "beautyshelf_repurchase_scroll_fix_";

    @Test
    void v19ToV21AssignLegacyEventsConvertAdditionalEventsAndBackfillFalse() throws Exception {
        String databaseUrl = requiredEnvironment("ACQUISITION_EVENT_INTEGRATION_DB_URL");
        String username = requiredEnvironment("ACQUISITION_EVENT_INTEGRATION_DB_USERNAME");
        String password = requiredEnvironment("ACQUISITION_EVENT_INTEGRATION_DB_PASSWORD");
        String databaseName = databaseName(databaseUrl);
        assertThat(databaseName).startsWith(DATABASE_PREFIX);
        createDatabaseIfNeeded(databaseUrl, databaseName, username, password);

        Flyway.configure()
            .dataSource(databaseUrl, username, password)
            .target("18")
            .load()
            .migrate();

        try (Connection connection = DriverManager.getConnection(databaseUrl, username, password)) {
            try (Statement statement = connection.createStatement()) {
                assertThat(singleString(statement, "select database()")).startsWith(DATABASE_PREFIX);
            }
            long userId = insert(connection,
                "insert into users (email, password, nickname, login_type, role, status) values (?, ?, ?, ?, ?, ?)",
                "acquisition@example.com", "password", "acquisition", "LOCAL", "USER", "ACTIVE");
            long productId = insert(connection,
                "insert into products (user_id, category_id, product_type, brand, product_name) values (?, ?, ?, ?, ?)",
                userId, 1L, "NORMAL", "Legacy brand", "Legacy product");
            insert(connection,
                "insert into product_units (product_id, expiration_date, registered_date, usage_status, usage_deadline_policy) values (?, ?, ?, ?, ?)",
                productId, "2027-12-31", "2026-07-24", "UNOPENED", "RECOMMENDED_DATE");
            insert(connection,
                "insert into product_units (product_id, expiration_date, registered_date, usage_status, usage_deadline_policy) values (?, ?, ?, ?, ?)",
                productId, "2028-12-31", "2026-07-24", "IN_USE", "RECOMMENDED_DATE");
        }

        Flyway v19Flyway = Flyway.configure()
            .dataSource(databaseUrl, username, password)
            .target("19")
            .load();
        v19Flyway.migrate();

        try (Connection connection = DriverManager.getConnection(databaseUrl, username, password)) {
            long productId;
            try (Statement statement = connection.createStatement()) {
                productId = singleLong(statement, "select id from products where product_name = 'Legacy product'");
            }
            insert(connection,
                "insert into acquisition_events (product_id, event_type) values (?, ?)",
                productId, "REPURCHASE");
        }

        Flyway flyway = Flyway.configure().dataSource(databaseUrl, username, password).load();
        flyway.migrate();

        try (Connection connection = DriverManager.getConnection(databaseUrl, username, password);
             Statement statement = connection.createStatement()) {
            assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("21");
            assertThat(singleLong(statement, "select count(*) from product_units where acquisition_event_id is null")).isZero();
            assertThat(singleLong(statement, "select count(*) from acquisition_events where event_type = 'LEGACY'")).isEqualTo(1);
            assertThat(singleLong(statement, "select count(distinct acquisition_event_id) from product_units")).isEqualTo(1);
            assertThat(singleLong(statement, "select count(*) from acquisition_events where event_type = 'REPURCHASE'")).isZero();
            assertThat(singleLong(statement, "select count(*) from acquisition_events where event_type = 'ADDITIONAL'")).isEqualTo(1);
            assertThat(singleLong(statement, "select count(*) from acquisition_events where counts_as_repurchase = true")).isZero();
            assertThat(singleLong(statement, "select count(*) from information_schema.columns where table_schema = database() and table_name = 'acquisition_events' and column_name = 'counts_as_repurchase' and is_nullable = 'NO'")).isEqualTo(1);
        }
    }

    private long insert(Connection connection, String sql, Object... values) throws Exception {
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            for (int index = 0; index < values.length; index += 1) {
                statement.setObject(index + 1, values[index]);
            }
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    private long singleLong(Statement statement, String sql) throws Exception {
        try (ResultSet result = statement.executeQuery(sql)) {
            result.next();
            return result.getLong(1);
        }
    }

    private String singleString(Statement statement, String sql) throws Exception {
        try (ResultSet result = statement.executeQuery(sql)) {
            result.next();
            return result.getString(1);
        }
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
            throw new IllegalStateException("Could not create the temporary acquisition event integration database.", exception);
        }
    }
}
