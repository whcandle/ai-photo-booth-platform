package com.mg.platform.web.admin.dto;

import com.mg.platform.service.AdminPaymentsService;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class PaymentDetailView {
    private PaymentView payment;
    private Long subscriptionCount;
    private Long pointsLedgerCount;

    public static PaymentDetailView fromServiceDto(AdminPaymentsService.PaymentDetailDto dto) {
        return new PaymentDetailView(
                PaymentView.fromBillRecord(dto.getBill()),
                dto.getSubscriptionCount(),
                dto.getPointsLedgerCount()
        );
    }
}
