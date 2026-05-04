package com.mg.platform.repo;

import com.mg.platform.domain.SysCustomRequirement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

@Repository
public interface SysCustomRequirementRepository extends JpaRepository<SysCustomRequirement, Long>, JpaSpecificationExecutor<SysCustomRequirement> {
}
