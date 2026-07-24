package com.beautyshelf.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.beautyshelf.security.AccountStatusException;
import com.beautyshelf.security.AuthenticatedUser;
import com.beautyshelf.security.CustomUserDetailsService;
import com.beautyshelf.user.LoginType;
import com.beautyshelf.user.User;
import com.beautyshelf.user.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.test.util.ReflectionTestUtils;

class CustomUserDetailsServiceTest {

    private final UserRepository userRepository = mock(UserRepository.class);
    private final CustomUserDetailsService service = new CustomUserDetailsService(userRepository);

    @Test
    void loadsLatestDatabaseRoleForActiveUser() {
        User admin = User.createAdmin("admin@example.com", "encoded", "Admin");
        ReflectionTestUtils.setField(admin, "id", 1L);
        when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(admin));

        AuthenticatedUser result = (AuthenticatedUser) service.loadUserByUsername("admin@example.com");

        assertThat(result.getAuthorities()).extracting("authority").containsExactly("ROLE_ADMIN");
    }

    @Test
    void rejectsSuspendedUserEvenWithExistingJwtSubject() {
        User user = user();
        user.suspend("reason");
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service.loadUserByUsername("user@example.com"))
            .isInstanceOfSatisfying(AccountStatusException.class,
                exception -> assertThat(exception.getCode()).isEqualTo("ACCOUNT_SUSPENDED"));
    }

    @Test
    void rejectsWithdrawnUserEvenWithExistingJwtSubject() {
        User user = user();
        user.withdraw();
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service.loadUserByUsername("user@example.com"))
            .isInstanceOfSatisfying(AccountStatusException.class,
                exception -> assertThat(exception.getCode()).isEqualTo("ACCOUNT_WITHDRAWN"));
    }

    @Test
    void rejectsDeletedUser() {
        when(userRepository.findByEmail("missing@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.loadUserByUsername("missing@example.com"))
            .isInstanceOf(UsernameNotFoundException.class);
    }

    private User user() {
        return new User("user@example.com", "encoded", "User", LoginType.LOCAL);
    }
}
