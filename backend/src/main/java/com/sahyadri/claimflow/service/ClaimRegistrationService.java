
package com.sahyadri.claimflow.service;

import com.sahyadri.claimflow.entity.Claim;
import com.sahyadri.claimflow.repository.ClaimRepository;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Profile("!loader-check")
@Service
public class ClaimRegistrationService {

    private static final List<DateTimeFormatter> POLICY_DATE_FORMATS = List.of(
            DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("dd-MM-uuuu", Locale.ROOT),
            DateTimeFormatter.ofPattern("dd/MM/uuuu", Locale.ROOT)
    );

    private final JdbcTemplate jdbcTemplate;
    private final ClaimRepository claimRepository;

    public ClaimRegistrationService(
            JdbcTemplate jdbcTemplate,
            ClaimRepository claimRepository) {

        this.jdbcTemplate = jdbcTemplate;
        this.claimRepository = claimRepository;
    }

    @Transactional
    public Claim registerClaim(Claim claim) {

        if (claim == null) {
            throw new IllegalArgumentException("Claim details are required");
        }

        if (claim.getPolicyNumber() == null
                || claim.getPolicyNumber().isBlank()) {
            throw new IllegalArgumentException(
                    "A policy number is required to register a claim");
        }

        if (claim.getDateOfLoss() == null) {
            throw new IllegalArgumentException(
                    "A date of loss is required to register a claim");
        }

        List<Map<String, Object>> policies = jdbcTemplate.queryForList(
                "SELECT start_dt, end_dt " +
                "FROM imported_policy " +
                "WHERE pol_no = ? " +
                "ORDER BY imported_policy_id DESC LIMIT 1",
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

        // BRD Section 7.3 R8 and Section 11 Rule 6:
        // Coverage is inclusive of both the start date and end date.
        if (lossDate.isBefore(startDate) || lossDate.isAfter(endDate)) {
            throw new IllegalArgumentException(
                    "Policy cover is not in force on the date of loss");
        }

        // Save only after confirming that cover is active on the date of loss.
        return claimRepository.save(claim);
    }

    private LocalDate parsePolicyDate(String value) {

        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    "Policy coverage dates are missing or invalid");
        }

        for (DateTimeFormatter formatter : POLICY_DATE_FORMATS) {
            try {
                return LocalDate.parse(value.trim(), formatter);
            } catch (DateTimeParseException ignored) {
                // Try the next supported date format.
            }
        }

        throw new IllegalArgumentException(
                "Policy coverage dates are missing or invalid");
    }
}
