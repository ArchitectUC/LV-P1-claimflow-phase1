package com.sahyadri.claimflow.stage;

import com.sahyadri.claimflow.entity.Claim;
import com.sahyadri.claimflow.service.AuthService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Excluded in loader modes, which run headless without the web/login slice.
@RestController
@Profile("!loader & !loader-check")
@RequestMapping("/api/claims")
public class ClaimStageController {

    private final ClaimStageService claimStageService;

    public ClaimStageController(ClaimStageService claimStageService) {
        this.claimStageService = claimStageService;
    }

    public record MoveRequest(@NotNull ClaimStage toStage, String remarks) {}

    @PostMapping("/{claimId}/stage")
    public Claim move(
            @PathVariable Long claimId,
            @Valid @RequestBody MoveRequest request,
            @AuthenticationPrincipal AuthService.SessionUser user
    ) {
        return claimStageService.move(claimId, user.companyId(), user.userId(), request.toStage(), request.remarks());
    }
}
