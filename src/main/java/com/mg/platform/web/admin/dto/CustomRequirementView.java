package com.mg.platform.web.admin.dto;

import com.mg.platform.domain.SysCustomRequirement;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class CustomRequirementView {
    private Long reqId;
    private Long merchantId;
    private String merchantName;
    private String reqType;
    private String reqDesc;
    private String status;
    private String delFlag;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String remark;

    public static CustomRequirementView fromEntity(SysCustomRequirement entity, String merchantName) {
        CustomRequirementView view = new CustomRequirementView();
        view.setReqId(entity.getReqId());
        view.setMerchantId(entity.getMerchantId());
        view.setMerchantName(merchantName);
        view.setReqType(entity.getReqType());
        view.setReqDesc(entity.getReqDesc());
        view.setStatus(entity.getStatus());
        view.setDelFlag(entity.getDelFlag());
        view.setCreateTime(entity.getCreateTime());
        view.setUpdateTime(entity.getUpdateTime());
        view.setRemark(entity.getRemark());
        return view;
    }
}
