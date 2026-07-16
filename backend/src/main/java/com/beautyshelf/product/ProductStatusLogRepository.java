package com.beautyshelf.product;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductStatusLogRepository extends JpaRepository<ProductStatusLog, Long> {

    @Query("""
        select log.changedAt
        from ProductStatusLog log
        where log.productUnit.id = :productUnitId
        and log.toStatus = :toStatus
        order by log.changedAt desc
        """)
    List<LocalDateTime> findChangedDatesByProductUnitIdAndToStatus(
        @Param("productUnitId") Long productUnitId,
        @Param("toStatus") UsageStatus toStatus,
        Pageable pageable
    );
}
