package com.beautyshelf.notification;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

@EnabledIfEnvironmentVariable(named = "RUN_MYSQL_NOTIFICATION_MIGRATION_INTEGRATION", matches = "true")
class NotificationSettingMigrationMySqlIntegrationTest {

    @Test
    void v35ToV36PreservesUserChoiceAndAlertTime() throws Exception {
        String url = requiredEnvironment("NOTIFICATION_MIGRATION_DB_URL");
        if (!url.matches("^jdbc:mysql://(localhost|127\\.0\\.0\\.1):3306/beautyshelf_notification_migration_integration_[a-z0-9_]+\\?.*$")) {
            throw new IllegalStateException("Migration test requires a disposable local MySQL schema.");
        }
        String username = requiredEnvironment("NOTIFICATION_MIGRATION_DB_USERNAME");
        String password = requiredEnvironment("NOTIFICATION_MIGRATION_DB_PASSWORD");
        Flyway throughV35 = Flyway.configure().dataSource(url, username, password)
            .locations("classpath:db/migration").target(MigrationVersion.fromVersion("35")).load();
        throughV35.migrate();
        assertThat(throughV35.info().current().getVersion().getVersion()).isEqualTo("35");

        try (Connection connection = DriverManager.getConnection(url, username, password);
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                insert into users (email, password, nickname, login_type)
                values ('notification-migration@example.test', 'hash', 'migration-user', 'LOCAL')
                """);
            statement.executeUpdate("""
                insert into user_notification_settings
                    (user_id, expiry_alert_enabled, alert_time, expired_alert_enabled, chatbot_alert_enabled)
                select id, false, '11:59:00', false, true
                from users where email = 'notification-migration@example.test'
                """);
        }

        Flyway latest = Flyway.configure().dataSource(url, username, password)
            .locations("classpath:db/migration").load();
        latest.migrate();
        latest.validate();
        assertThat(latest.info().current().getVersion().getVersion()).isEqualTo("36");

        try (Connection connection = DriverManager.getConnection(url, username, password);
             PreparedStatement columns = connection.prepareStatement("""
                 select column_name from information_schema.columns
                 where table_schema = database() and table_name = 'user_notification_settings'
                 """);
             ResultSet result = columns.executeQuery()) {
            java.util.Set<String> names = new java.util.HashSet<>();
            while (result.next()) {
                names.add(result.getString(1));
            }
            assertThat(names).contains("alert_time", "expired_alert_enabled")
                .doesNotContain("expiry_alert_enabled", "chatbot_alert_enabled");
        }
        try (Connection connection = DriverManager.getConnection(url, username, password);
             PreparedStatement setting = connection.prepareStatement("""
                 select alert_time, expired_alert_enabled from user_notification_settings
                 """);
             ResultSet result = setting.executeQuery()) {
            assertThat(result.next()).isTrue();
            assertThat(result.getTime(1).toLocalTime()).isEqualTo(java.time.LocalTime.of(11, 59));
            assertThat(result.getBoolean(2)).isFalse();
        }
    }

    private static String requiredEnvironment(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(name + " is required.");
        }
        return value;
    }
}
