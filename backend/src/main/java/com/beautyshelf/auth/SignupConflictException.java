package com.beautyshelf.auth;

public class SignupConflictException extends RuntimeException {
    public SignupConflictException() {
        super("이미 사용 중인 이메일 또는 닉네임입니다.");
    }
}
