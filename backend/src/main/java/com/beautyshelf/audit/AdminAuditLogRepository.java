package com.beautyshelf.audit;

import java.time.LocalDateTime;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AdminAuditLogRepository extends JpaRepository<AdminAuditLog, Long> {
    @Query("""
        select l from AdminAuditLog l
        where (:query is null or lower(l.actorName) like :query or lower(l.actorEmail) like :query
          or lower(l.action) like :query or lower(l.target) like :query or lower(coalesce(l.detail, '')) like :query)
          and (:area is null or l.area = :area)
          and (:from is null or l.createdAt >= :from)
          and (:to is null or l.createdAt < :to)
        order by l.createdAt desc, l.id desc
        """)
    Page<AdminAuditLog> search(@Param("query") String query, @Param("area") String area,
                               @Param("from") LocalDateTime from, @Param("to") LocalDateTime to, Pageable pageable);
    long countByArea(String area);
}
