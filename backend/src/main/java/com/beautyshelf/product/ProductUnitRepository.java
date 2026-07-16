package com.beautyshelf.product;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductUnitRepository extends JpaRepository<ProductUnit, Long> {

    @EntityGraph(attributePaths = {"product", "product.user", "product.category"})
    List<ProductUnit> findByUsageStatusIn(List<UsageStatus> usageStatuses);

    @EntityGraph(attributePaths = {"product", "product.category", "product.units"})
    Optional<ProductUnit> findByIdAndProductUserId(Long id, Long userId);

    @EntityGraph(attributePaths = {"product", "product.category"})
    List<ProductUnit> findByProductUserId(Long userId);

    @EntityGraph(attributePaths = {"product", "product.user", "product.category"})
    List<ProductUnit> findByProductUserIdAndUsageStatusIn(Long userId, List<UsageStatus> usageStatuses);

    @Query("""
        select unit
        from ProductUnit unit
        join fetch unit.product product
        join fetch product.category
        where product.user.id = :userId
        and unit.usageStatus = :usageStatus
        order by unit.updatedAt desc
        """)
    List<ProductUnit> findByUserIdAndUsageStatusOrderByUpdatedAtDesc(
        @Param("userId") Long userId,
        @Param("usageStatus") UsageStatus usageStatus
    );

    List<ProductUnit> findByProductIdAndProductUserIdOrderByIdAsc(Long productId, Long userId);

    @Modifying
    @Query("""
        delete from ProductUnit unit
        where unit.id = :unitId
        and unit.product.id in (
            select product.id
            from Product product
            where product.user.id = :userId
        )
        """)
    int deleteByIdAndUserId(@Param("unitId") Long unitId, @Param("userId") Long userId);
}
