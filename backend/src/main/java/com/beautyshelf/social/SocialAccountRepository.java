package com.beautyshelf.social;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SocialAccountRepository extends JpaRepository<SocialAccount, Long> {

    Optional<SocialAccount> findByProviderAndProviderUserId(SocialProvider provider, String providerUserId);

    Optional<SocialAccount> findByUserIdAndProvider(Long userId, SocialProvider provider);

    boolean existsByUserIdAndProvider(Long userId, SocialProvider provider);

    void deleteByUserIdAndProvider(Long userId, SocialProvider provider);
}
