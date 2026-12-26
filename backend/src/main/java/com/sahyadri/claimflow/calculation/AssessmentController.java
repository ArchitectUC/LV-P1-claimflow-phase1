package com.sahyadri.claimflow.calculation;

import com.sahyadri.claimflow.service.AuthService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

// Excluded in loader modes, which run headless without the web/login slice.
@RestController
@Profile("!loader & !loader-check")
@RequestMapping("/api/claims")
public class AssessmentController {

    private final AssessmentService assessmentService;

    public AssessmentController(AssessmentService assessmentService) {
        this.assessmentService = assessmentService;
    }

    public record LineRequest(
            @NotBlank String description,
            @NotNull LineType type,
            PartMaterial material,
            @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal claimedAmount) {}

    public record AssessmentRequest(
            @NotNull VehicleClass vehicleClass,
            Integer engineCc,
            @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal voluntaryExcess,
            @NotEmpty List<@NotNull @Valid LineRequest> lines) {}

    @PostMapping("/{claimId}/assessment/calculate")
    public AssessmentResult calculate(
            @PathVariable Long claimId,
            @Valid @RequestBody AssessmentRequest request,
            @AuthenticationPrincipal AuthService.SessionUser user) {
        List<ClaimLine> lines;
        try {
            lines = request.lines().stream()
                    .map(l -> new ClaimLine(l.description(), l.type(), l.material(), l.claimedAmount()))
                    .toList();
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage());
        }
        return assessmentService.calculate(claimId, user.companyId(), request.vehicleClass(), request.engineCc(),
                request.voluntaryExcess(), lines);
    }
}
