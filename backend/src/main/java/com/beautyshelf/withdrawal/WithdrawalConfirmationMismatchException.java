package com.beautyshelf.withdrawal;

public class WithdrawalConfirmationMismatchException extends RuntimeException {
    public WithdrawalConfirmationMismatchException() {
        super("탈퇴 확인 문구가 일치하지 않습니다.");
    }
}
