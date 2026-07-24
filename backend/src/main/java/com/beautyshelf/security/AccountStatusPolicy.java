package com.beautyshelf.security;

import com.beautyshelf.user.User;
import com.beautyshelf.user.UserStatus;

public final class AccountStatusPolicy {

    private AccountStatusPolicy() {
    }

    public static void requireActive(User user) {
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw AccountStatusException.forStatus(user.getStatus());
        }
    }
}
