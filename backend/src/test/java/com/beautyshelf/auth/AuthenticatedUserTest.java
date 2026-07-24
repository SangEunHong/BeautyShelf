package com.beautyshelf.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.beautyshelf.security.AuthenticatedUser;
import com.beautyshelf.user.UserRole;
import org.junit.jupiter.api.Test;

class AuthenticatedUserTest {

    @Test
    void userRoleCreatesRoleUserAuthority() {
        AuthenticatedUser user = new AuthenticatedUser(1L, "user@example.com", "encoded", UserRole.USER);

        assertThat(user.getAuthorities()).extracting("authority").containsExactly("ROLE_USER");
    }

    @Test
    void adminRoleCreatesRoleAdminAuthority() {
        AuthenticatedUser admin = new AuthenticatedUser(1L, "admin@example.com", "encoded", UserRole.ADMIN);

        assertThat(admin.getAuthorities()).extracting("authority").containsExactly("ROLE_ADMIN");
    }
}
