package com.mg.platform.repo;

import com.mg.platform.domain.TemplateBuild;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TemplateBuildRepository extends JpaRepository<TemplateBuild, Long> {
    List<TemplateBuild> findByDraftId(Long draftId);
    List<TemplateBuild> findByDraftIdAndStatus(Long draftId, String status);
    List<TemplateBuild> findByStatusOrderByUpdatedAtDesc(String status);
}
