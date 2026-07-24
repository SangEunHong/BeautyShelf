package com.beautyshelf.user;

import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserNotificationSettingRepository extends JpaRepository<UserNotificationSetting, Long> {

    Optional<UserNotificationSetting> findByUserId(Long userId);

    void deleteByUserId(Long userId);

    @Query("""
        select user.id
        from User user
        where exists (
            select setting.id
            from UserNotificationSetting setting
            where setting.user = user
            and (setting.expiryAlertEnabled = true or setting.expiredAlertEnabled = true)
            and setting.alertTime = :alertTime
        )
        or (
            not exists (
                select setting.id
                from UserNotificationSetting setting
                where setting.user = user
            )
            and :alertTime = :defaultAlertTime
        )
        """)
    List<Long> findEnabledUserIdsByAlertTime(
        @Param("alertTime") LocalTime alertTime,
        @Param("defaultAlertTime") LocalTime defaultAlertTime
    );
}
