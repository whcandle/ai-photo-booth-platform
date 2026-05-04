package com.mg.platform.service;

import com.mg.platform.domain.Merchant;
import com.mg.platform.domain.WithdrawRequest;
import com.mg.platform.domain.enums.WithdrawStatus;
import com.mg.platform.repo.UserRepository;
import com.mg.platform.repo.WithdrawRequestRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminWithdrawServiceTest {
    @Mock
    private WithdrawRequestRepository withdrawRequestRepository;
    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private AdminWithdrawService adminWithdrawService;

    @Test
    void shouldFilterByLegacyStatusCode() {
        Merchant merchant = new Merchant();
        merchant.setId(1L);
        merchant.setName("M1");

        WithdrawRequest pending = new WithdrawRequest();
        pending.setId(1L);
        pending.setRequestNo("WDR001");
        pending.setMerchant(merchant);
        pending.setAmount(new BigDecimal("10"));
        pending.setStatus(WithdrawStatus.PENDING);

        WithdrawRequest approved = new WithdrawRequest();
        approved.setId(2L);
        approved.setRequestNo("WDR002");
        approved.setMerchant(merchant);
        approved.setAmount(new BigDecimal("20"));
        approved.setStatus(WithdrawStatus.APPROVED);

        when(withdrawRequestRepository.findAll(org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "id")))
                .thenReturn(List.of(approved, pending));

        AdminWithdrawService.PagedWithdrawRequestsView page =
                adminWithdrawService.listWithdrawRequests(1L, "0", 1, 10);
        assertEquals(1, page.total());
        assertEquals("WDR001", page.records().get(0).getRequestNo());
        assertEquals("0", page.records().get(0).getStatusCode());
        assertEquals("PENDING", page.records().get(0).getStatus());
    }

    @Test
    void shouldRejectAlreadyHandledRequest() {
        WithdrawRequest approved = new WithdrawRequest();
        approved.setId(2L);
        approved.setStatus(WithdrawStatus.APPROVED);
        when(withdrawRequestRepository.findById(2L)).thenReturn(Optional.of(approved));

        assertThrows(RuntimeException.class, () -> adminWithdrawService.approve(2L, null, null));
    }
}

