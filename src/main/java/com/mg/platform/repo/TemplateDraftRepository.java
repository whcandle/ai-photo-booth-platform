package com.mg.platform.repo;

import com.mg.platform.domain.TemplateDraft;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TemplateDraftRepository extends JpaRepository<TemplateDraft, Long> {
    List<TemplateDraft> findByTemplateId(Long templateId);
    List<TemplateDraft> findByTemplateIdAndStatus(Long templateId, String status);
    List<TemplateDraft> findByStatusOrderByUpdatedAtDesc(String status);

    Optional<TemplateDraft> findFirstByTemplate_IdAndBaseVersion_IdAndStatusOrderByUpdatedAtDesc(
            Long templateId,
            Long baseVersionId,
            String status
    );
}
