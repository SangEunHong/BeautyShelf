package com.beautyshelf.withdrawal;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

class WithdrawalCoordinatorTest {

    private final WithdrawalService withdrawalService = mock(WithdrawalService.class);
    private final KakaoWithdrawalClient kakaoWithdrawalClient = mock(KakaoWithdrawalClient.class);
    private final WithdrawalCoordinator coordinator = new WithdrawalCoordinator(withdrawalService, kakaoWithdrawalClient);
    private final WithdrawalRequest request = new WithdrawalRequest(null, "탈퇴합니다");

    @Test
    void localWithdrawalDoesNotCallKakao() {
        when(withdrawalService.kakaoProviderIdForWithdrawal(1L, request)).thenReturn(Optional.empty());

        coordinator.withdraw(1L, request);

        verify(kakaoWithdrawalClient, never()).unlink(org.mockito.ArgumentMatchers.anyString());
        verify(withdrawalService).withdraw(1L, request);
    }

    @Test
    void kakaoWithdrawalUnlinksProviderIdBeforeLocalDeletion() {
        when(withdrawalService.kakaoProviderIdForWithdrawal(1L, request)).thenReturn(Optional.of("123456789"));

        coordinator.withdraw(1L, request);

        InOrder order = inOrder(withdrawalService, kakaoWithdrawalClient);
        order.verify(withdrawalService).kakaoProviderIdForWithdrawal(1L, request);
        order.verify(kakaoWithdrawalClient).unlink("123456789");
        order.verify(withdrawalService).withdraw(1L, request);
    }

    @Test
    void kakaoFailureDoesNotDeleteLocalAccount() {
        when(withdrawalService.kakaoProviderIdForWithdrawal(1L, request)).thenReturn(Optional.of("123456789"));
        doThrow(new KakaoUnlinkException()).when(kakaoWithdrawalClient).unlink("123456789");

        assertThatThrownBy(() -> coordinator.withdraw(1L, request)).isInstanceOf(KakaoUnlinkException.class);

        verify(withdrawalService, never()).withdraw(1L, request);
    }
}
