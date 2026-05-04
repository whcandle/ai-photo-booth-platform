package com.mg.platform.repo;

import com.mg.platform.domain.LegacyWithdrawRequestRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

@Repository
public interface LegacyWithdrawRequestRepository extends JpaRepository<LegacyWithdrawRequestRecord, Long>, JpaSpecificationExecutor<LegacyWithdrawRequestRecord> {
}
