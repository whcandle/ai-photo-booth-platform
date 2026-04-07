package com.mg.platform.service;

import com.mg.platform.domain.Template;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 管理端模板列表查询条件（服务端过滤，配合分页）。
 */
public final class AdminTemplateListSpecifications {

    private AdminTemplateListSpecifications() {}

    public static Specification<Template> forAdminList(
            boolean includeDeleted,
            String search,
            String type,
            String designerType,
            String status) {
        return (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (!includeDeleted) {
                p.add(cb.isNull(root.get("deletedAt")));
            }
            if (StringUtils.hasText(search)) {
                String term = escapeLike(search.trim().toLowerCase());
                String like = "%" + term + "%";
                p.add(
                        cb.or(
                                cb.like(cb.lower(root.get("code")), like, '\\'),
                                cb.like(cb.lower(root.get("name")), like, '\\')));
            }
            if (StringUtils.hasText(type)) {
                p.add(cb.equal(cb.upper(root.get("type")), type.trim().toUpperCase()));
            }
            if (StringUtils.hasText(designerType)) {
                p.add(cb.equal(root.get("designerType"), designerType.trim()));
            }
            if (StringUtils.hasText(status)) {
                p.add(cb.equal(cb.upper(root.get("status")), status.trim().toUpperCase()));
            }
            return cb.and(p.toArray(new Predicate[0]));
        };
    }

    private static String escapeLike(String raw) {
        return raw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
