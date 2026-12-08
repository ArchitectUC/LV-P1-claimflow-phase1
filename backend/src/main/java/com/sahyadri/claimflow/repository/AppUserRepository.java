package com.sahyadri.claimflow.repository;

import com.sahyadri.claimflow.entity.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {
    Optional<AppUser> findByCompanyIdAndEmailIgnoreCase(Long companyId, String email);
}