package com.beautyshelf.withdrawal;

public class KakaoUnlinkException extends RuntimeException {

    public KakaoUnlinkException() {
        super("회원 탈퇴 처리 중 문제가 발생했습니다. 잠시 후 다시 시도해주세요.");
    }
}
