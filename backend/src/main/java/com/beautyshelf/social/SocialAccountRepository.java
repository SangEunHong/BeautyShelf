package com.beautyshelf.social;

import java.util.Optional;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SocialAccountRepository extends JpaRepository<SocialAccount, Long> {

    Optional<SocialAccount> findByProviderAndProviderUserId(SocialProvider provider, String providerUserId);

    Optional<SocialAccount> findByUserIdAndProvider(Long userId, SocialProvider provider);

    List<SocialAccount> findAllByUserId(Long userId);

    void deleteByUserId(Long userId);

    boolean existsByUserIdAndProvider(Long userId, SocialProvider provider);

    boolean existsByUserId(Long userId);

    void deleteByUserIdAndProvider(Long userId, SocialProvider provider);
}
