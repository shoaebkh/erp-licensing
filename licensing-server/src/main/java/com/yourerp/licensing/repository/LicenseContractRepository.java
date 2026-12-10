package com.yourerp.licensing.repository;

import com.yourerp.licensing.domain.LicenseContract;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface LicenseContractRepository extends JpaRepository<LicenseContract, UUID> {

    @Query("SELECT c FROM LicenseContract c JOIN FETCH c.customer WHERE c.apiKeyHash = :apiKeyHash")
    Optional<LicenseContract> findByApiKeyHashWithCustomer(@Param("apiKeyHash") String apiKeyHash);
}
