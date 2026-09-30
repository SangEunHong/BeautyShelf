package com.beautyshelf.withdrawal;

import org.springframework.stereotype.Service;

@Service
public class WithdrawalCoordinator {

    private final WithdrawalService withdrawalService;
    private final KakaoWithdrawalClient kakaoWithdrawalClient;

    public WithdrawalCoordinator(WithdrawalService withdrawalService, KakaoWithdrawalClient kakaoWithdrawalClient) {
        this.withdrawalService = withdrawalService;
        this.kakaoWithdrawalClient = kakaoWithdrawalClient;
    }

    public void withdraw(Long userId, WithdrawalRequest request) {
        withdrawalService.kakaoProviderIdForWithdrawal(userId, request)
            .ifPresent(kakaoWithdrawalClient::unlink);
        withdrawalService.withdraw(userId, request);
    }
}
