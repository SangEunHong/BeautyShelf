package com.beautyshelf.user;

import java.util.List;
import java.util.Optional;
import java.time.LocalDateTime;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Long> {

    boolean existsByEmail(String email);

    Optional<User> findByEmail(String email);

    boolean existsByNickname(String nickname);

    boolean existsByNicknameAndIdNot(String nickname, Long id);

    List<User> findAllByNameAndNickname(String name, String nickname);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select user from User user where user.id = :userId")
    Optional<User> findByIdForUpdate(@Param("userId") Long userId);

    List<User> findAllByNickname(String nickname);

    long countByRoleAndStatusIn(UserRole role, List<UserStatus> statuses);

    long countByRoleAndStatus(UserRole role, UserStatus status);

    long countByRoleAndLoginTypeAndStatusIn(UserRole role, LoginType loginType, List<UserStatus> statuses);

    List<User> findTop5ByRoleAndStatusInOrderByCreatedAtDesc(UserRole role, List<UserStatus> statuses);
    List<User> findByRoleAndStatusInAndCreatedAtAfterOrderByCreatedAtAsc(UserRole role, List<UserStatus> statuses, LocalDateTime createdAt);

    @Query(
        value = """
            select user
            from User user
            where user.role = :role
            and user.status in :statuses
            and (:loginType is null or user.loginType = :loginType)
            and (:status is null or user.status = :status)
            and (
                :query is null
                or lower(user.email) like :query
                or lower(user.nickname) like :query
            )
            """,
        countQuery = """
            select count(user)
            from User user
            where user.role = :role
            and user.status in :statuses
            and (:loginType is null or user.loginType = :loginType)
            and (:status is null or user.status = :status)
            and (
                :query is null
                or lower(user.email) like :query
                or lower(user.nickname) like :query
            )
            """
    )
    Page<User> findAdminUsers(
        @Param("role") UserRole role,
        @Param("statuses") List<UserStatus> statuses,
        @Param("query") String query,
        @Param("loginType") LoginType loginType,
        @Param("status") UserStatus status,
        Pageable pageable
    );
}
