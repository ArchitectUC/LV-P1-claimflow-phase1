package com.sahyadri.claimflow.repository;

import com.sahyadri.claimflow.entity.ClaimDocument;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DocumentRepository extends JpaRepository<ClaimDocument, Long> {

    List<ClaimDocument> findByClaimIdAndCompanyIdOrderByDocumentId(Long claimId, Long companyId);

    Optional<ClaimDocument> findByDocumentIdAndCompanyId(Long documentId, Long companyId);

    boolean existsByClaimIdAndDocTypeAndVerifiedTrue(Long claimId, String docType);
}