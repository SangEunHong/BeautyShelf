package com.beautyshelf.notification;

import java.time.LocalDateTime;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationDeliveryLogRepository extends JpaRepository<NotificationDeliveryLog, Long> {
    void deleteByUserId(Long userId);
    @EntityGraph(attributePaths = {"user", "product", "productUnit"})
    @Query(value = """
        select l from NotificationDeliveryLog l
        where (:query is null or lower(l.user.nickname) like lower(concat('%', :query, '%'))
          or lower(l.user.email) like lower(concat('%', :query, '%'))
          or lower(l.product.productName) like lower(concat('%', :query, '%'))
          or lower(l.product.brand) like lower(concat('%', :query, '%')))
          and (:type is null or l.notificationType = :type)
          and (:status is null or l.status = :status)
          and (:fromDate is null or l.createdAt >= :fromDate)
          and (:toDate is null or l.createdAt < :toDate)
        order by l.createdAt desc
        """,
        countQuery = """
        select count(l) from NotificationDeliveryLog l
        where (:query is null or lower(l.user.nickname) like lower(concat('%', :query, '%'))
          or lower(l.user.email) like lower(concat('%', :query, '%'))
          or lower(l.product.productName) like lower(concat('%', :query, '%'))
          or lower(l.product.brand) like lower(concat('%', :query, '%')))
          and (:type is null or l.notificationType = :type)
          and (:status is null or l.status = :status)
          and (:fromDate is null or l.createdAt >= :fromDate)
          and (:toDate is null or l.createdAt < :toDate)
        """)
    Page<NotificationDeliveryLog> search(@Param("query") String query, @Param("type") NotificationType type,
        @Param("status") NotificationDeliveryStatus status, @Param("fromDate") LocalDateTime fromDate,
        @Param("toDate") LocalDateTime toDate, Pageable pageable);
}
