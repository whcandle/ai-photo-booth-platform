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

    /** 同模板下指定状态的最新一条（不按基线版本过滤），用于克隆时回退到最近 PUBLISHED 快照。 */
    Optional<TemplateDraft> findFirstByTemplate_IdAndStatusOrderByUpdatedAtDesc(Long templateId, String status);
}
