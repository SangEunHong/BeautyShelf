package com.beautyshelf.category;

import java.util.List;
import java.util.Collection;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    List<Category> findAllByActiveTrueOrderByDisplayOrderAscNameAsc();

    long countByActiveTrue();

    long countByName(String name);

    long countByActiveTrueAndName(String name);

    List<Category> findAllByOrderByDisplayOrderAscIdAsc();

    List<Category> findAllByParentIdOrderByDisplayOrderAscIdAsc(Long parentId);

    boolean existsByParentId(Long parentId);

    boolean existsByParentIdIsNullAndNameIgnoreCase(String name);

    boolean existsByParentIdAndNameIgnoreCase(Long parentId, String name);

    boolean existsByParentIdIsNullAndNameIgnoreCaseAndIdNot(String name, Long id);

    boolean existsByParentIdAndNameIgnoreCaseAndIdNot(Long parentId, String name, Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select category from Category category where category.id = :categoryId")
    Optional<Category> findByIdForUpdate(@Param("categoryId") Long categoryId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select category from Category category where category.id in :categoryIds")
    List<Category> findAllByIdForUpdate(@Param("categoryIds") Collection<Long> categoryIds);
}
