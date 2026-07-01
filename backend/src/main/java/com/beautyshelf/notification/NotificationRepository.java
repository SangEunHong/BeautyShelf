package com.beautyshelf.notification;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    boolean existsByProductUnitIdAndNotificationType(Long productUnitId, NotificationType notificationType);

    @EntityGraph(attributePaths = {"product", "productUnit"})
    List<Notification> findByUserIdOrderByReadAscCreatedAtDesc(Long userId);

    @EntityGraph(attributePaths = {"product", "productUnit"})
    List<Notification> findTop5ByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<Notification> findByIdAndUserId(Long id, Long userId);
}
