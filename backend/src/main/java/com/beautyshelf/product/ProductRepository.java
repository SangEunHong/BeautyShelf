package com.beautyshelf.product;

import com.beautyshelf.common.api.IdCountProjection;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

public interface ProductRepository extends JpaRepository<Product, Long> {

    @EntityGraph(attributePaths = {"category", "units"})
    List<Product> findByUserIdOrderByCreatedAtDesc(Long userId);

    @EntityGraph(attributePaths = {"category", "units"})
    Optional<Product> findByIdAndUserId(Long id, Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select product from Product product where product.id = :productId and product.user.id = :userId")
    Optional<Product> findByIdAndUserIdForUpdate(
        @Param("productId") Long productId,
        @Param("userId") Long userId
    );

    @Modifying
    @Query("delete from Product product where product.user.id = :userId")
    int deleteAllByUserId(@Param("userId") Long userId);

    List<Product> findTop50ByUserIdAndImageUrlIsNotNullOrderByUpdatedAtDesc(Long userId);
    long countByUserId(Long userId);

    long countByCategoryId(Long categoryId);

    boolean existsByCategoryId(Long categoryId);

    @Query("""
        select product.user.id as id, count(product) as count
        from Product product
        where product.user.id in :userIds
        group by product.user.id
        """)
    List<IdCountProjection> countByUserIds(@Param("userIds") Collection<Long> userIds);

    @Query("""
        select product.category.id as id, count(product) as count
        from Product product
        where product.category.id in :categoryIds
        group by product.category.id
        """)
    List<IdCountProjection> countByCategoryIds(@Param("categoryIds") Collection<Long> categoryIds);
}
