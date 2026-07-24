package com.beautyshelf.withdrawal;

public class AdminWithdrawalNotAllowedException extends RuntimeException {
    public AdminWithdrawalNotAllowedException() {
        super("관리자 계정은 이 기능으로 탈퇴할 수 없습니다.");
    }
}
