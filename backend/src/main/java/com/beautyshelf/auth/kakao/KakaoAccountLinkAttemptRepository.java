package com.beautyshelf.auth.kakao;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface KakaoAccountLinkAttemptRepository extends JpaRepository<KakaoAccountLinkAttempt, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select attempt from KakaoAccountLinkAttempt attempt where attempt.tokenHash = :tokenHash")
    Optional<KakaoAccountLinkAttempt> findByTokenHashForUpdate(@Param("tokenHash") String tokenHash);
}
