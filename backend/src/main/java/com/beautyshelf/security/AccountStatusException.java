package com.beautyshelf.security;

import com.beautyshelf.user.UserStatus;
import org.springframework.security.core.AuthenticationException;

public class AccountStatusException extends AuthenticationException {

    private final String code;

    private AccountStatusException(String code, String message) {
        super(message);
        this.code = code;
    }

    public static AccountStatusException suspended() {
        return new AccountStatusException("ACCOUNT_SUSPENDED", "이용이 제한된 계정입니다.");
    }

    public static AccountStatusException withdrawn() {
        return new AccountStatusException("ACCOUNT_WITHDRAWN", "탈퇴한 계정입니다.");
    }

    public static AccountStatusException forStatus(UserStatus status) {
        return switch (status) {
            case SUSPENDED -> suspended();
            case WITHDRAWN -> withdrawn();
            case ACTIVE -> throw new IllegalArgumentException("Active users do not have an account status error.");
        };
    }

    public String getCode() {
        return code;
    }
}
