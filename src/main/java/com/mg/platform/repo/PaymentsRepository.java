package com.mg.platform.repo;

import com.mg.platform.domain.Payments;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PaymentsRepository extends JpaRepository<Payments, Long> {
    List<Payments> findByMerchantIdOrderByIdDesc(Long merchantId);
}

