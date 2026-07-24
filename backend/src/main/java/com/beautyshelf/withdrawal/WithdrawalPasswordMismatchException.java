package com.beautyshelf.withdrawal;

public class WithdrawalPasswordMismatchException extends RuntimeException {
    public WithdrawalPasswordMismatchException() {
        super("비밀번호가 일치하지 않습니다.");
    }
}
