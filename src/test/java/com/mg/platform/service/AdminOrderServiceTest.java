package com.mg.platform.service;

import com.mg.platform.domain.Merchant;
import com.mg.platform.domain.OrderRecord;
import com.mg.platform.domain.enums.OrderStatus;
import com.mg.platform.repo.OrderRecordRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminOrderServiceTest {
    @Mock
    private OrderRecordRepository orderRecordRepository;

    @InjectMocks
    private AdminOrderService adminOrderService;

    @Test
    void shouldFilterByLegacyStatusCodeAndOrderNo() {
        Merchant merchant = new Merchant();
        merchant.setId(1L);
        merchant.setName("M1");

        OrderRecord paid = new OrderRecord();
        paid.setId(10L);
        paid.setMerchant(merchant);
        paid.setOrderNo("ORD-PAID-001");
        paid.setAmount(new BigDecimal("12.34"));
        paid.setStatus(OrderStatus.PAID);

        OrderRecord pending = new OrderRecord();
        pending.setId(11L);
        pending.setMerchant(merchant);
        pending.setOrderNo("ORD-PENDING-001");
        pending.setAmount(new BigDecimal("9.99"));
        pending.setStatus(OrderStatus.PENDING);

        when(orderRecordRepository.findAll(org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "id")))
                .thenReturn(List.of(pending, paid));

        AdminOrderService.PagedOrdersView page = adminOrderService.listOrders(1L, "1", "PAID", 1, 10);
        assertEquals(1, page.total());
        assertEquals("ORD-PAID-001", page.records().get(0).getOrderNo());
        assertEquals("1", page.records().get(0).getStatusCode());
        assertEquals("PAID", page.records().get(0).getStatus());
    }
}

