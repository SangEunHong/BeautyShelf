package com.beautyshelf.withdrawal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class AccountRejoinCooldownScheduler {
    private static final Logger log = LoggerFactory.getLogger(AccountRejoinCooldownScheduler.class);
    private final AccountRejoinCooldownService cooldownService;
    public AccountRejoinCooldownScheduler(AccountRejoinCooldownService cooldownService) { this.cooldownService = cooldownService; }
    @Scheduled(cron = "${app.account-rejoin.cleanup-cron:0 0 3 * * *}")
    public void deleteExpiredCooldowns() {
        int deletedCount = cooldownService.deleteExpiredCooldowns();
        if (deletedCount > 0) log.info("Deleted {} expired account rejoin cooldown records.", deletedCount);
    }
}
