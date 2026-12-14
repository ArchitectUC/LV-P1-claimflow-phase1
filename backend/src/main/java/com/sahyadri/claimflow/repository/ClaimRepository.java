package com.sahyadri.claimflow.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.sahyadri.claimflow.entity.Claim;

public interface ClaimRepository extends JpaRepository<Claim, Long> {
    List<Claim> findAllByCompanyIdOrderByClaimIdDesc(Long companyId);
        Optional<Claim> findByClaimIdAndCompanyId(Long claimId, Long companyId);
}