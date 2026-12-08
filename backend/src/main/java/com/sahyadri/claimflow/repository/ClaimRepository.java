package com.sahyadri.claimflow.repository;

import com.sahyadri.claimflow.entity.Claim;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ClaimRepository extends JpaRepository<Claim, Long> {
    List<Claim> findAllByCompanyIdOrderByClaimIdDesc(Long companyId);
}