package com.mg.platform.repo;

import com.mg.platform.domain.LegacyOrderRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

@Repository
public interface LegacyOrderRepository extends JpaRepository<LegacyOrderRecord, Long>, JpaSpecificationExecutor<LegacyOrderRecord> {
}
