package com.beautyshelf.security;

import java.util.Collection;
import java.util.List;
import com.beautyshelf.user.UserRole;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public class AuthenticatedUser implements UserDetails {

    private final Long userId;
    private final String email;
    private final String password;
    private final UserRole role;
    private final long authVersion;

    public AuthenticatedUser(Long userId, String email, String password, UserRole role) {
        this(userId, email, password, role, 0);
    }

    public AuthenticatedUser(Long userId, String email, String password, UserRole role, long authVersion) {
        this.userId = userId;
        this.email = email;
        this.password = password;
        this.role = role;
        this.authVersion = authVersion;
    }

    public Long userId() {
        return userId;
    }

    public long authVersion() {
        return authVersion;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return email;
    }
}
