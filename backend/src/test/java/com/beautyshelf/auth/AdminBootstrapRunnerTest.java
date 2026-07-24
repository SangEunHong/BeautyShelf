package com.beautyshelf.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.beautyshelf.config.AdminBootstrapRunner;
import com.beautyshelf.user.LoginType;
import com.beautyshelf.user.User;
import com.beautyshelf.user.UserRepository;
import com.beautyshelf.user.UserRole;
import com.beautyshelf.user.UserStatus;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.security.crypto.password.PasswordEncoder;

class AdminBootstrapRunnerTest {

    private final UserRepository userRepository = mock(UserRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final ApplicationArguments arguments = mock(ApplicationArguments.class);

    @Test
    void disabledBootstrapDoesNothing() {
        runner(false).run(arguments);

        verifyNoInteractions(userRepository, passwordEncoder);
    }

    @Test
    void enabledBootstrapCreatesActiveAdminWhenAccountDoesNotExist() {
        when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("password!")).thenReturn("encoded");

        runner(true).run(arguments);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assertThat(saved.getEmail()).isEqualTo("admin@example.com");
        assertThat(saved.getPassword()).isEqualTo("encoded");
        assertThat(saved.getLoginType()).isEqualTo(LoginType.LOCAL);
        assertThat(saved.getRole()).isEqualTo(UserRole.ADMIN);
        assertThat(saved.getStatus()).isEqualTo(UserStatus.ACTIVE);
    }

    @Test
    void repeatedBootstrapDoesNotDuplicateOrOverwriteExistingAdmin() {
        User existingAdmin = User.createAdmin("admin@example.com", "existing-hash", "Admin");
        when(userRepository.findByEmail("admin@example.com"))
            .thenReturn(Optional.empty(), Optional.of(existingAdmin));
        when(passwordEncoder.encode("password!")).thenReturn("new-hash");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        AdminBootstrapRunner runner = runner(true);

        runner.run(arguments);
        runner.run(arguments);

        verify(userRepository, times(1)).save(any(User.class));
        verify(passwordEncoder, times(1)).encode("password!");
        assertThat(existingAdmin.getPassword()).isEqualTo("existing-hash");
    }

    @Test
    void existingUserIsNeverPromoted() {
        User existingUser = new User("admin@example.com", "hash", "User", LoginType.LOCAL);
        when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(existingUser));

        assertThatThrownBy(() -> runner(true).run(arguments))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("never promoted or restored");
        verify(userRepository, never()).save(any(User.class));
        verify(passwordEncoder, never()).encode(anyString());
        assertThat(existingUser.getRole()).isEqualTo(UserRole.USER);
    }

    @Test
    void suspendedAdminIsNeverRestored() {
        User existingAdmin = User.createAdmin("admin@example.com", "hash", "Admin");
        existingAdmin.suspend("reason");
        when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(existingAdmin));

        assertThatThrownBy(() -> runner(true).run(arguments))
            .isInstanceOf(IllegalStateException.class);
        assertThat(existingAdmin.getStatus()).isEqualTo(UserStatus.SUSPENDED);
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void withdrawnAdminIsNeverRestored() {
        User existingAdmin = User.createAdmin("admin@example.com", "hash", "Admin");
        existingAdmin.withdraw();
        when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(existingAdmin));

        assertThatThrownBy(() -> runner(true).run(arguments))
            .isInstanceOf(IllegalStateException.class);
        assertThat(existingAdmin.getStatus()).isEqualTo(UserStatus.WITHDRAWN);
        verify(userRepository, never()).save(any(User.class));
    }

    private AdminBootstrapRunner runner(boolean enabled) {
        return new AdminBootstrapRunner(
            userRepository,
            passwordEncoder,
            enabled,
            " ADMIN@example.com ",
            "password!",
            " BeautyShelf Admin "
        );
    }
}
