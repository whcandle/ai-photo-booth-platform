package com.mg.platform.repo;

import com.mg.platform.domain.PointsLedger;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PointsLedgerRepository extends JpaRepository<PointsLedger, Long> {
    List<PointsLedger> findByMerchantIdOrderByIdDesc(Long merchantId);
    long countByMerchantId(Long merchantId);
}

