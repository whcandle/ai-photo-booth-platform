package com.mg.platform.repo;

import com.mg.platform.domain.SysTieredPrice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SysTieredPriceRepository extends JpaRepository<SysTieredPrice, Long> {
    List<SysTieredPrice> findAllByOrderByMinPointsAscPriceIdAsc();
}
