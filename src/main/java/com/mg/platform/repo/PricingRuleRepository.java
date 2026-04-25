package com.mg.platform.repo;

import com.mg.platform.domain.PricingRule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface PricingRuleRepository extends JpaRepository<PricingRule, Long> {

    @Query("""
            select pr from PricingRule pr
            where pr.scope = 'GLOBAL'
              and pr.templateId = :templateId
              and pr.effectiveFrom <= :now
              and (pr.effectiveTo is null or pr.effectiveTo > :now)
            order by pr.effectiveFrom desc, pr.id desc
            """)
    List<PricingRule> findApplicableGlobalRule(
            @Param("templateId") Long templateId,
            @Param("now") LocalDateTime now
    );
}

