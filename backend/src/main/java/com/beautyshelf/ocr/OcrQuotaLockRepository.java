package com.beautyshelf.ocr;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

interface OcrQuotaLockRepository extends JpaRepository<OcrQuotaLock, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select quotaLock from OcrQuotaLock quotaLock where quotaLock.id = 1")
    Optional<OcrQuotaLock> lockForReservation();
}
