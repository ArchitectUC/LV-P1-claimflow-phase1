
package com.sahyadri.claimflow.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.context.annotation.Profile;

import java.util.Locale;

@Profile("!loader & !loader-check")
@Service
public class ClaimNumberService {
    private final JdbcTemplate jdbcTemplate;

    public ClaimNumberService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Generates the next claim number for a branch and financial year.
     *
     * IMPORTANT:
     * This method must be called from an existing transaction.
     * The caller's transaction must also save the claim so that a
     * failed claim registration rolls back the counter increment.
     */
    public String generateNextClaimNumber(
            Long branchId,
            Long companyId,
            String branchCode,
            int financialYearStart) {

        // Create the counter row if this is the first claim
        // for this branch and financial year.
        jdbcTemplate.update("""
            INSERT INTO claim_number_counter
                (branch_id, company_id, financial_year_start, last_number)
            VALUES (?, ?, ?, 0)
            ON CONFLICT (branch_id, financial_year_start) DO NOTHING
            """,
            branchId,
            companyId,
            financialYearStart
        );

        // Lock the counter row. Concurrent registrations for the
        // same branch and financial year must wait for one another.
        Long currentNumber = jdbcTemplate.queryForObject("""
            SELECT last_number
            FROM claim_number_counter
            WHERE branch_id = ?
              AND company_id = ?
              AND financial_year_start = ?
            FOR UPDATE
            """,
            Long.class,
            branchId,
            companyId,
            financialYearStart
        );

        if (currentNumber == null) {
            throw new IllegalStateException(
                "Unable to retrieve claim number counter."
            );
        }

        long nextNumber = Math.addExact(currentNumber, 1L);

        // Update the counter within the same transaction.
        jdbcTemplate.update("""
            UPDATE claim_number_counter
            SET last_number = ?,
                updated_at = NOW()
            WHERE branch_id = ?
              AND company_id = ?
              AND financial_year_start = ?
            """,
            nextNumber,
            branchId,
            companyId,
            financialYearStart
        );

        // Minimum four digits; expands naturally beyond 9999.
        return String.format(
            Locale.ROOT,
            "%s-%d-%04d",
            branchCode,
            financialYearStart,
            nextNumber
        );
    }
}
