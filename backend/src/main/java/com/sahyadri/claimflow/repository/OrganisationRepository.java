package com.sahyadri.claimflow.repository;

import com.sahyadri.claimflow.entity.Organisation;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface OrganisationRepository extends JpaRepository<Organisation, Long> {
    Optional<Organisation> findByCodeIgnoreCase(String code);
}