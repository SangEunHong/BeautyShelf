package com.beautyshelf.product;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AcquisitionEventRepository extends JpaRepository<AcquisitionEvent, Long> {

    @Query("""
        select distinct event.product.id
        from AcquisitionEvent event
        where event.product.user.id = :userId
        and event.product.id in :productIds
        and event.type = com.beautyshelf.product.AcquisitionEventType.ADDITIONAL
        and event.countsAsRepurchase = true
        and exists (
            select unit.id
            from ProductUnit unit
            where unit.acquisitionEvent.id = event.id
        )
        """)
    List<Long> findRepurchaseProductIdsByUserIdAndProductIds(
        @Param("userId") Long userId,
        @Param("productIds") Collection<Long> productIds
    );

    @Query("""
        select distinct event.product.id
        from AcquisitionEvent event
        where event.product.user.id = :userId
        and event.type = com.beautyshelf.product.AcquisitionEventType.ADDITIONAL
        and event.countsAsRepurchase = true
        and exists (
            select unit.id
            from ProductUnit unit
            where unit.acquisitionEvent.id = event.id
        )
        """)
    List<Long> findRepurchaseProductIdsByUserId(@Param("userId") Long userId);

    @Query("""
        select count(event)
        from AcquisitionEvent event
        where event.product.id = :productId
        and event.type = com.beautyshelf.product.AcquisitionEventType.ADDITIONAL
        and event.countsAsRepurchase = true
        and exists (
            select unit.id
            from ProductUnit unit
            where unit.acquisitionEvent.id = event.id
        )
        """)
    long countNonEmptyRepurchaseEventsByProductId(@Param("productId") Long productId);
}
