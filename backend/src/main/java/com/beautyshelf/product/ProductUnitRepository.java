package com.beautyshelf.product;

import com.beautyshelf.common.api.IdCountProjection;
import com.beautyshelf.statistics.BrandStatisticsResponse;
import com.beautyshelf.statistics.CategoryStatisticsResponse;
import com.beautyshelf.statistics.CategoryUsageStatusCountProjection;
import com.beautyshelf.user.UserRole;
import com.beautyshelf.user.UserStatus;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.time.LocalDate;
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

    long countByAcquisitionEventId(Long acquisitionEventId);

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

    @Query("select count(unit) from ProductUnit unit where unit.product.user.id = :userId")
    long countByUserId(@Param("userId") Long userId);

    @Query("select count(unit) from ProductUnit unit where unit.product.user.id = :userId and unit.usageStatus in :statuses")
    long countCurrentOwnedByUserId(@Param("userId") Long userId, @Param("statuses") Collection<UsageStatus> statuses);

    @Query("select count(unit) from ProductUnit unit where unit.product.user.id = :userId and unit.usageStatus in :statuses and unit.expirationDate > :today and unit.expirationDate <= :soonDate")
    long countCurrentOwnedExpiringSoon(@Param("userId") Long userId, @Param("statuses") Collection<UsageStatus> statuses, @Param("today") LocalDate today, @Param("soonDate") LocalDate soonDate);

    @Query("select count(unit) from ProductUnit unit where unit.product.user.id = :userId and unit.usageStatus in :statuses and unit.expirationDate < :today")
    long countCurrentOwnedExpired(@Param("userId") Long userId, @Param("statuses") Collection<UsageStatus> statuses, @Param("today") LocalDate today);

    @Query("""
        select unit.product.user.id as id, count(unit) as count
        from ProductUnit unit
        where unit.product.user.id in :userIds
        group by unit.product.user.id
        """)
    List<IdCountProjection> countByUserIds(@Param("userIds") Collection<Long> userIds);

    @Query("""
        select count(unit)
        from ProductUnit unit
        where unit.product.user.role = :role
        and unit.product.user.status in :statuses
        """)
    long countForUsers(
        @Param("role") UserRole role,
        @Param("statuses") Collection<UserStatus> statuses
    );

    @Query("""
        select unit.usageStatus as status, count(unit) as count
        from ProductUnit unit
        where unit.product.user.role = :role
        and unit.product.user.status in :statuses
        group by unit.usageStatus
        """)
    List<UsageStatusCountProjection> countByUsageStatusForUsers(
        @Param("role") UserRole role,
        @Param("statuses") Collection<UserStatus> statuses
    );

    @Query("""
        select unit.usageStatus as status, count(unit) as count
        from ProductUnit unit
        where unit.product.user.id = :userId
        group by unit.usageStatus
        """)
    List<UsageStatusCountProjection> countByUsageStatusForUser(@Param("userId") Long userId);

    @Query("""
        select new com.beautyshelf.statistics.BrandStatisticsResponse(
            unit.product.brand,
            count(distinct unit.product.id),
            count(unit)
        )
        from ProductUnit unit
        where unit.product.user.id = :userId
        and unit.usageStatus in :usageStatuses
        and unit.product.category.name <> '미분류'
        group by unit.product.brand
        order by count(unit) desc
        """)
    List<BrandStatisticsResponse> findCurrentOwnedBrandStatistics(
        @Param("userId") Long userId,
        @Param("usageStatuses") Collection<UsageStatus> usageStatuses
    );

    @Query("""
        select new com.beautyshelf.statistics.CategoryStatisticsResponse(
            unit.product.category.id,
            unit.product.category.name,
            count(distinct unit.product.id),
            count(unit)
        )
        from ProductUnit unit
        where unit.product.user.id = :userId
        and unit.usageStatus in :usageStatuses
        and unit.product.category.name <> '미분류'
        group by unit.product.category.id, unit.product.category.name
        order by count(unit) desc
        """)
    List<CategoryStatisticsResponse> findCurrentOwnedCategoryStatistics(
        @Param("userId") Long userId,
        @Param("usageStatuses") Collection<UsageStatus> usageStatuses
    );

    @Query("""
        select new com.beautyshelf.statistics.CategoryUsageStatusCountProjection(
            unit.product.category.id,
            unit.product.category.name,
            unit.usageStatus,
            count(unit)
        )
        from ProductUnit unit
        where unit.product.user.id = :userId
        and unit.usageStatus in :usageStatuses
        group by unit.product.category.id, unit.product.category.name, unit.usageStatus
        """)
    List<CategoryUsageStatusCountProjection> findUsageResultCountsByCategory(
        @Param("userId") Long userId,
        @Param("usageStatuses") Collection<UsageStatus> usageStatuses
    );

    @Query("""
        select new com.beautyshelf.statistics.ProductUsageStatisticsProjection(
            unit.product.id,
            unit.product.brand,
            unit.product.productName,
            unit.product.shadeName,
            count(unit),
            sum(case when unit.usageStatus in :currentStatuses then 1 else 0 end),
            sum(case when unit.usageStatus = :finishedStatus then 1 else 0 end),
            sum(case when unit.usageStatus = :discardedStatus then 1 else 0 end)
        )
        from ProductUnit unit
        where unit.product.user.id = :userId
        group by unit.product.id, unit.product.brand, unit.product.productName, unit.product.shadeName
        """)
    List<com.beautyshelf.statistics.ProductUsageStatisticsProjection> findProductUsageStatistics(
        @Param("userId") Long userId,
        @Param("currentStatuses") Collection<UsageStatus> currentStatuses,
        @Param("finishedStatus") UsageStatus finishedStatus,
        @Param("discardedStatus") UsageStatus discardedStatus
    );
}
