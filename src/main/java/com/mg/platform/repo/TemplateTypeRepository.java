package com.mg.platform.repo;

import com.mg.platform.domain.TemplateType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TemplateTypeRepository extends JpaRepository<TemplateType, Long> {

    @Query("SELECT t FROM TemplateType t WHERE t.code = :code AND t.deletedAt IS NULL")
    Optional<TemplateType> findByCodeAndNotDeleted(@Param("code") String code);

    @Query("SELECT t.code FROM TemplateType t WHERE t.deletedAt IS NULL AND t.enabled = true ORDER BY t.sortOrder ASC, t.code ASC")
    List<String> findEnabledCodesOrdered();

    List<TemplateType> findAllByDeletedAtIsNullOrderBySortOrderAscCodeAsc();

    boolean existsByCodeAndDeletedAtIsNull(String code);
}
