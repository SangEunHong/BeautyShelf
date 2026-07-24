package com.beautyshelf.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class UserTest {

    @Test
    void newUserDefaultsToUserRoleAndActiveStatus() {
        User user = localUser();

        assertThat(user.getRole()).isEqualTo(UserRole.USER);
        assertThat(user.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(user.getStatusChangedAt()).isNull();
        assertThat(user.getWithdrawnAt()).isNull();
    }

    @Test
    void adminFactoryCreatesActiveLocalAdministrator() {
        User admin = User.createAdmin("admin@example.com", "encoded", "Admin");

        assertThat(admin.getLoginType()).isEqualTo(LoginType.LOCAL);
        assertThat(admin.getRole()).isEqualTo(UserRole.ADMIN);
        assertThat(admin.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(admin.isTermsAgreed()).isTrue();
        assertThat(admin.isPrivacyAgreed()).isTrue();
    }

    @Test
    void activeUserCanBeSuspendedAndSuspendedUserCanBeActivated() {
        User user = localUser();

        user.suspend("  policy violation  ");

        assertThat(user.getStatus()).isEqualTo(UserStatus.SUSPENDED);
        assertThat(user.getStatusReason()).isEqualTo("policy violation");
        assertThat(user.getStatusChangedAt()).isNotNull();

        user.activate();

        assertThat(user.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(user.getStatusReason()).isNull();
        assertThat(user.getStatusChangedAt()).isNotNull();
    }

    @Test
    void activeUserCanBeWithdrawn() {
        User user = localUser();

        user.withdraw();

        assertThat(user.getStatus()).isEqualTo(UserStatus.WITHDRAWN);
        assertThat(user.getStatusChangedAt()).isNotNull();
        assertThat(user.getWithdrawnAt()).isNotNull();
        assertThat(user.getStatusChangedAt()).isEqualTo(user.getWithdrawnAt());
        assertThat(user.getStatusReason()).isNull();
    }

    @Test
    void suspendedUserCanBeWithdrawn() {
        User user = localUser();
        user.suspend("reason");

        user.withdraw();

        assertThat(user.getStatus()).isEqualTo(UserStatus.WITHDRAWN);
        assertThat(user.getWithdrawnAt()).isNotNull();
        assertThat(user.getStatusReason()).isNull();
    }

    @Test
    void withdrawnUserCannotBeActivatedOrSuspended() {
        User user = localUser();
        user.withdraw();

        assertThatThrownBy(user::activate)
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("cannot be reactivated");
        assertThatThrownBy(() -> user.suspend("reason"))
            .isInstanceOf(IllegalStateException.class);
    }

    private User localUser() {
        return new User("user@example.com", "encoded", "User", LoginType.LOCAL);
    }
}
