package com.sahyadri.claimflow.calculation;

import com.sahyadri.claimflow.entity.Claim;
import com.sahyadri.claimflow.repository.ClaimRepository;
import com.sahyadri.claimflow.stage.ClaimStage;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

// Excluded in loader modes, which run headless without the web/login slice.
@Service
@Profile("!loader & !loader-check")
public class AssessmentService {

    private final ClaimRepository claimRepository;
    private final JdbcTemplate jdbcTemplate;

    public AssessmentService(ClaimRepository claimRepository, JdbcTemplate jdbcTemplate) {
        this.claimRepository = claimRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    /** Calculates without saving. IDV, year and add-ons come from the policy, never from the caller. */
    @Transactional(readOnly = true)
    public AssessmentResult calculate(Long claimId, Long companyId, VehicleClass vehicleClass, Integer engineCc,
                                      BigDecimal voluntaryExcess, List<ClaimLine> lines) {
        Claim claim = claimRepository.findByClaimIdAndCompanyId(claimId, companyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Claim not found"));

        ClaimStage stage = ClaimStage.valueOf(claim.getCurrentStage());
        if (stage != ClaimStage.INSPECTED && stage != ClaimStage.ASSESSED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A claim can be assessed only when INSPECTED or ASSESSED, not " + stage);
        }

        // Same row that registration checked the cover against.
        List<Map<String, Object>> policies = jdbcTemplate.queryForList(
                """
                SELECT idv, mfg_yr, addon
                FROM imported_policy
                WHERE pol_no = ?
                ORDER BY imported_policy_id DESC
                LIMIT 1
                """,
                claim.getPolicyNumber());
        if (policies.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Policy not found");
        }
        Map<String, Object> policy = policies.get(0);

        try {
            PolicyTerms terms = PolicyTerms.parse((String) policy.get("idv"), (String) policy.get("mfg_yr"),
                    (String) policy.get("addon"));
            return ClaimCalculator.calculate(new AssessmentInput(terms.idv(), terms.manufactureYear(),
                    claim.getDateOfLoss(), terms.zeroDepreciation(), vehicleClass, engineCc, voluntaryExcess, lines));
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage());
        }
    }
}
