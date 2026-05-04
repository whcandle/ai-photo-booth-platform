package com.mg.platform.web.admin.dto;

import com.mg.platform.domain.LegacyMerchantPointLogRecord;
import com.mg.platform.domain.PointsLedger;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.Locale;

@Data
public class PointsLedgerView {
    private Long id;
    private Long merchantId;
    private String typeCode;
    private String type;
    private Integer delta;
    private String refType;
    private Long refId;
    private String note;
    private Long createdByUserId;
    private LocalDateTime createdAt;

    public static PointsLedgerView fromEntity(PointsLedger entity) {
        PointsLedgerView view = new PointsLedgerView();
        view.setId(entity.getId());
        view.setMerchantId(entity.getMerchantId());
        view.setTypeCode(entity.getType() != null ? entity.getType().getCode() : null);
        view.setType(entity.getType() != null ? entity.getType().name() : null);
        view.setDelta(entity.getDelta());
        view.setRefType(entity.getRefType());
        view.setRefId(entity.getRefId());
        view.setNote(entity.getNote());
        view.setCreatedByUserId(entity.getCreatedByUserId());
        view.setCreatedAt(entity.getCreatedAt());
        return view;
    }

    public static PointsLedgerView fromLegacyEntity(LegacyMerchantPointLogRecord entity) {
        PointsLedgerView view = new PointsLedgerView();
        view.setId(entity.getLogId());
        view.setMerchantId(entity.getMerchantId());
        view.setTypeCode(normalizeTypeCode(entity.getChangeType()));
        view.setType(normalizeTypeName(entity.getChangeType(), entity.getAction()));
        view.setDelta(entity.getChangeAmount());
        view.setRefType(entity.getAction());
        view.setRefId(entity.getRelatedId());
        view.setNote(entity.getRemark());
        view.setCreatedByUserId(null);
        view.setCreatedAt(entity.getCreateTime());
        return view;
    }

    private static String normalizeTypeCode(String changeType) {
        if (changeType == null || changeType.isBlank()) {
            return "ADJUST";
        }
        return switch (changeType.trim().toLowerCase(Locale.ROOT)) {
            case "recharge" -> "CREDIT_PURCHASE";
            case "refund" -> "CREDIT_GRANT";
            case "consume" -> "CONSUME_IMAGE";
            default -> "ADJUST";
        };
    }

    private static String normalizeTypeName(String changeType, String action) {
        if (changeType == null || changeType.isBlank()) {
            return "ADJUST";
        }
        String normalized = changeType.trim().toLowerCase(Locale.ROOT);
        if ("consume".equals(normalized)) {
            String actionText = action == null ? "" : action.toLowerCase(Locale.ROOT);
            return actionText.contains("video") ? "CONSUME_VIDEO" : "CONSUME_IMAGE";
        }
        return normalizeTypeCode(changeType);
    }
}

