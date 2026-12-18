package com.sahyadri.claimflow.stage;

import java.time.OffsetDateTime;
import java.util.List;

import com.sahyadri.claimflow.document.DocType;
import com.sahyadri.claimflow.document.DocumentService;
import com.sahyadri.claimflow.entity.Claim;
import com.sahyadri.claimflow.entity.StageHistory;
import com.sahyadri.claimflow.repository.ClaimRepository;
import com.sahyadri.claimflow.repository.StageHistoryRepository;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

// Excluded in loader modes, which run headless without the web/login slice.
@Service
@Profile("!loader & !loader-check")
public class ClaimStageService {

    private final ClaimRepository claimRepository;
    private final StageHistoryRepository stageHistoryRepository;
    private final DocumentService documentService;

    public ClaimStageService(ClaimRepository claimRepository, StageHistoryRepository stageHistoryRepository,
                             DocumentService documentService) {
        this.claimRepository = claimRepository;
        this.stageHistoryRepository = stageHistoryRepository;
        this.documentService = documentService;
    }

    /** Moves a claim to the next stage and records who did it and when, in one transaction. */
    @Transactional
    public Claim move(Long claimId, Long companyId, Long userId, ClaimStage toStage, String remarks) {
        Claim claim = claimRepository.findByClaimIdAndCompanyId(claimId, companyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Claim not found"));

        ClaimStage fromStage = ClaimStage.valueOf(claim.getCurrentStage());
        if (!fromStage.canMoveTo(toStage)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Move from " + fromStage + " to " + toStage + " is not allowed");
        }
        
                // Design document: leaving ASSESSED is gated on the required documents.
        if (fromStage == ClaimStage.ASSESSED) {
            List<DocType> missing = documentService.missingRequiredDocs(claimId, companyId);
            if (!missing.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Missing required documents: " + missing);
            }
        }
        OffsetDateTime now = OffsetDateTime.now();

        StageHistory history = new StageHistory();
        history.setCompanyId(companyId);
        history.setClaimId(claimId);
        history.setFromStage(fromStage.name());
        history.setToStage(toStage.name());
        history.setChangedByUserId(userId);
        history.setRemarks(remarks);
        history.setChangedAt(now);
        stageHistoryRepository.save(history);

        claim.setCurrentStage(toStage.name());
        claim.setUpdatedAt(now);
        return claimRepository.save(claim);
    }
}