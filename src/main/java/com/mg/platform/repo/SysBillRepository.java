package com.mg.platform.repo;

import com.mg.platform.domain.SysBillRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SysBillRepository extends JpaRepository<SysBillRecord, Long> {
    Page<SysBillRecord> findByMerchantId(Long merchantId, Pageable pageable);
}
