package com.mg.platform.repo;

import com.mg.platform.domain.TemplateVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface TemplateVersionRepository extends JpaRepository<TemplateVersion, Long> {
    List<TemplateVersion> findByTemplateIdAndStatus(Long templateId, String status);
    Optional<TemplateVersion> findByTemplateIdAndVersion(Long templateId, String version);
    List<TemplateVersion> findByTemplateIdOrderByIdDesc(Long templateId);

    /** JOIN FETCH template，避免列表聚合时懒加载异常；老数据仅有 package_url、无 key 时亦适用。 */
    @Query(
            "SELECT tv FROM TemplateVersion tv JOIN FETCH tv.template t "
                    + "WHERE t.id IN :templateIds AND tv.status = :status")
    List<TemplateVersion> findByTemplate_IdInAndStatus(
            @Param("templateIds") Collection<Long> templateIds,
            @Param("status") String status);
}
