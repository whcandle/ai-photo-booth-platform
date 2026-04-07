package com.mg.platform.repo;

import com.mg.platform.domain.Template;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TemplateRepository extends JpaRepository<Template, Long>, JpaSpecificationExecutor<Template> {
    Optional<Template> findByCode(String code);
    List<Template> findByStatus(String status);
    
    // Find by code excluding deleted
    Optional<Template> findByCodeAndDeletedAtIsNull(String code);
    
    // Find all excluding deleted
    @Query("SELECT t FROM Template t WHERE t.deletedAt IS NULL")
    List<Template> findAllNotDeleted();
    
    // Find all including deleted
    List<Template> findAll();
    
    // Find by ID excluding deleted
    @Query("SELECT t FROM Template t WHERE t.id = :id AND t.deletedAt IS NULL")
    Optional<Template> findByIdNotDeleted(Long id);

    /** 管理端列表分页 + 动态条件；预抓取 createdBy */
    @EntityGraph(attributePaths = {"createdBy"})
    @Override
    Page<Template> findAll(Specification<Template> spec, Pageable pageable);
}
