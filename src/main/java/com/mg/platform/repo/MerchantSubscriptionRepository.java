package com.mg.platform.repo;

import com.mg.platform.domain.MerchantSubscription;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MerchantSubscriptionRepository extends JpaRepository<MerchantSubscription, Long> {
    long countByMerchantId(Long merchantId);

    @Query("SELECT ms FROM MerchantSubscription ms " +
            "LEFT JOIN FETCH ms.merchant " +
            "LEFT JOIN FETCH ms.plan " +
            "WHERE ms.id = :id")
    Optional<MerchantSubscription> findByIdWithDetails(@Param("id") Long id);

    @Query("SELECT ms FROM MerchantSubscription ms " +
            "LEFT JOIN FETCH ms.merchant " +
            "LEFT JOIN FETCH ms.plan " +
            "WHERE ms.merchant.id = :merchantId " +
            "ORDER BY ms.id DESC")
    List<MerchantSubscription> findByMerchantIdWithDetails(@Param("merchantId") Long merchantId);
}

