
package com.sahyadri.claimflow.service;

import com.sahyadri.claimflow.entity.AppUser;
import com.sahyadri.claimflow.entity.Claim;
import com.sahyadri.claimflow.entity.StageHistory;
import com.sahyadri.claimflow.repository.AppUserRepository;
import com.sahyadri.claimflow.repository.ClaimRepository;
import com.sahyadri.claimflow.repository.StageHistoryRepository;

import org.springframework.context.annotation.Profile;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Profile("!loader & !loader-check")
@Service
public class ClaimRegistrationService {

    private static final ZoneId INDIA_ZONE =
            ZoneId.of("Asia/Kolkata");

    private static final List<DateTimeFormatter> POLICY_DATE_FORMATS = List.of(
            DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("dd-MM-uuuu", Locale.ROOT),
            DateTimeFormatter.ofPattern("dd/MM/uuuu", Locale.ROOT)
    );

    private final JdbcTemplate jdbcTemplate;
    private final ClaimRepository claimRepository;
    private final AppUserRepository appUserRepository;
    private final StageHistoryRepository stageHistoryRepository;
    private final ClaimNumberService claimNumberService;

    public ClaimRegistrationService(
            JdbcTemplate jdbcTemplate,
            ClaimRepository claimRepository,
            AppUserRepository appUserRepository,
            StageHistoryRepository stageHistoryRepository,
            ClaimNumberService claimNumberService) {

        this.jdbcTemplate = jdbcTemplate;
        this.claimRepository = claimRepository;
        this.appUserRepository = appUserRepository;
        this.stageHistoryRepository = stageHistoryRepository;
        this.claimNumberService = claimNumberService;
    }

    @Transactional
    public Claim registerClaim(
            AuthService.SessionUser sessionUser,
            Claim claim) {

        if (sessionUser == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authenticated session is required"
            );
        }

        if (claim == null) {
            throw new IllegalArgumentException(
                    "Claim details are required"
            );
        }

        if (claim.getPolicyNumber() == null
                || claim.getPolicyNumber().isBlank()) {
            throw new IllegalArgumentException(
                    "A policy number is required to register a claim"
            );
        }

        if (claim.getDateOfLoss() == null) {
            throw new IllegalArgumentException(
                    "A date of loss is required to register a claim"
            );
        }

        AppUser user = appUserRepository.findById(sessionUser.userId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Authenticated user not found"
                ));

        if (!user.getCompanyId().equals(sessionUser.companyId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "User does not belong to the authenticated company"
            );
        }

        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "User account is inactive"
            );
        }

        Long branchId = user.getBranchId();
        Long companyId = user.getCompanyId();

        if (branchId == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Your account is not assigned to a branch"
            );
        }

        String branchCode;

        try {
            branchCode = jdbcTemplate.queryForObject(
                    """
                    SELECT branch_code
                    FROM branch
                    WHERE branch_id = ?
                      AND company_id = ?
                      AND is_active = TRUE
                    """,
                    String.class,
                    branchId,
                    companyId
            );
        } catch (EmptyResultDataAccessException ex) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Assigned branch is missing or inactive"
            );
        }

        // R8: Validate policy coverage on date of loss.
        validatePolicyCover(claim);

        OffsetDateTime registrationTime =
                OffsetDateTime.now(INDIA_ZONE);

        // Indian financial year: April to March.
        int financialYearStart =
                registrationTime.getMonthValue() >= 4
                        ? registrationTime.getYear()
                        : registrationTime.getYear() - 1;

        // R9: Generate the next branch/year-specific number.
        String claimNumber =
                claimNumberService.generateNextClaimNumber(
                        branchId,
                        companyId,
                        branchCode,
                        financialYearStart
                );

        claim.setCompanyId(companyId);
        claim.setBranchId(branchId);
        claim.setClaimNumber(claimNumber);
        claim.setCurrentStage("REGISTERED");
        claim.setReportedAt(registrationTime);
        claim.setCreatedAt(registrationTime);
        claim.setUpdatedAt(registrationTime);

        Claim savedClaim = claimRepository.save(claim);

        StageHistory history = new StageHistory();
        history.setCompanyId(companyId);
        history.setClaimId(savedClaim.getClaimId());
        history.setFromStage(null);
        history.setToStage("REGISTERED");
        history.setChangedByUserId(user.getUserId());
        history.setRemarks("Claim registered");
        history.setChangedAt(registrationTime);

        stageHistoryRepository.save(history);

        return savedClaim;
    }

    private void validatePolicyCover(Claim claim) {

        List<Map<String, Object>> policies =
                jdbcTemplate.queryForList(
                        """
                        SELECT start_dt, end_dt
                        FROM imported_policy
                        WHERE pol_no = ?
                        ORDER BY imported_policy_id DESC
                        LIMIT 1
                        """,
                        claim.getPolicyNumber()
                );

        if (policies.isEmpty()) {
            throw new IllegalArgumentException("Policy not found");
        }

        Map<String, Object> policy = policies.get(0);

        LocalDate startDate =
                parsePolicyDate((String) policy.get("start_dt"));

        LocalDate endDate =
                parsePolicyDate((String) policy.get("end_dt"));

        LocalDate lossDate = claim.getDateOfLoss();

        if (lossDate.isBefore(startDate)
                || lossDate.isAfter(endDate)) {
            throw new IllegalArgumentException(
                    "Policy cover is not in force on the date of loss"
            );
        }
    }

    private LocalDate parsePolicyDate(String value) {

        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    "Policy coverage dates are missing or invalid"
            );
        }

        for (DateTimeFormatter formatter : POLICY_DATE_FORMATS) {
            try {
                return LocalDate.parse(value.trim(), formatter);
            } catch (DateTimeParseException ignored) {
                // Try the next supported format.
            }
        }

        throw new IllegalArgumentException(
                "Policy coverage dates are missing or invalid"
        );
    }
}
