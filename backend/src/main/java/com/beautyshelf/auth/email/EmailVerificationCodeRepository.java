package com.beautyshelf.auth.email;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailVerificationCodeRepository extends JpaRepository<EmailVerificationCode, Long> {

    Optional<EmailVerificationCode> findFirstByEmailAndPurposeOrderByCreatedAtDesc(
        String email,
        EmailVerificationPurpose purpose
    );

    Optional<EmailVerificationCode> findFirstByEmailAndPurposeAndVerifiedTrueAndUsedFalseOrderByVerifiedAtDesc(
        String email,
        EmailVerificationPurpose purpose
    );

    boolean existsByEmailAndPurposeAndCreatedAtAfter(
        String email,
        EmailVerificationPurpose purpose,
        LocalDateTime createdAt
    );

    List<EmailVerificationCode> findAllByEmailAndPurposeAndUsedFalse(
        String email,
        EmailVerificationPurpose purpose
    );

    void deleteByEmail(String email);
}
