package com.mg.platform.repo;

import com.mg.platform.domain.TemplateDraft;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TemplateDraftRepository extends JpaRepository<TemplateDraft, Long> {
    List<TemplateDraft> findByTemplateId(Long templateId);
    List<TemplateDraft> findByTemplateIdAndStatus(Long templateId, String status);
    List<TemplateDraft> findByStatusOrderByUpdatedAtDesc(String status);
}
