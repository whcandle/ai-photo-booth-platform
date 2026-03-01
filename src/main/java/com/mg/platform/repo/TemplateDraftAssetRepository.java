package com.mg.platform.repo;

import com.mg.platform.domain.TemplateDraftAsset;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TemplateDraftAssetRepository extends JpaRepository<TemplateDraftAsset, Long> {
    List<TemplateDraftAsset> findByDraftId(Long draftId);
    List<TemplateDraftAsset> findBySha256(String sha256);
}
