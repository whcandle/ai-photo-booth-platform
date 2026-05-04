package com.mg.platform.repo;

import com.mg.platform.domain.LegacyMerchantPointLogRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface LegacyMerchantPointLogRepository extends JpaRepository<LegacyMerchantPointLogRecord, Long> {
    Page<LegacyMerchantPointLogRecord> findByMerchantId(Long merchantId, Pageable pageable);
}
