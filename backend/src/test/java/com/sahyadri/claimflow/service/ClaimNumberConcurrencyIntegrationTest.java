
package com.sahyadri.claimflow.service;

import com.sahyadri.claimflow.entity.Claim;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({ClaimRegistrationService.class, ClaimNumberService.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@EnabledIfEnvironmentVariable(
        named = "RUN_POSTGRES_INTEGRATION_TESTS",
        matches = "true"
)
class ClaimNumberConcurrencyIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ClaimRegistrationService registrationService;

    private Long companyId;
    private Long branchId;
    private Long userId;

    private String policyNumber;

    private final String branchCode = "TST";

    private AuthService.SessionUser sessionUser;

    @BeforeEach
    void setUp() {
        String uniqueCode = UUID.randomUUID().toString()
                .replace("-", "")
                .substring(0, 12);

        companyId = jdbcTemplate.queryForObject(
                """
                INSERT INTO organisation (code, name)
                VALUES (?, ?)
                RETURNING company_id
                """,
                Long.class,
                "TEST-" + uniqueCode,
                "Claim Number Integration Test"
        );

        branchId = jdbcTemplate.queryForObject(
                """
                INSERT INTO branch
                    (company_id, branch_code, branch_name)
                VALUES (?, ?, ?)
                RETURNING branch_id
                """,
                Long.class,
                companyId,
                branchCode,
                "Test Branch"
        );

        userId = jdbcTemplate.queryForObject(
                """
                INSERT INTO app_user
                    (company_id, branch_id, full_name, email)
                VALUES (?, ?, ?, ?)
                RETURNING user_id
                """,
                Long.class,
                companyId,
                branchId,
                "Integration Test User",
                "test-" + uniqueCode + "@example.com"
        );

        policyNumber = "POL-" + uniqueCode;

        jdbcTemplate.update(
                """
                INSERT INTO imported_policy
                    (row_content_hash, pol_no, start_dt, end_dt)
                VALUES (?, ?, ?, ?)
                """,
                UUID.randomUUID().toString(),
                policyNumber,
                "01-01-2020",
                "31-12-2035"
        );

        sessionUser = new AuthService.SessionUser(userId, companyId);
    }

    @AfterEach
    void cleanUp() {
        if (companyId == null) {
            return;
        }

        jdbcTemplate.update(
                "DELETE FROM stage_history WHERE company_id = ?",
                companyId
        );

        jdbcTemplate.update(
                "DELETE FROM claim WHERE company_id = ?",
                companyId
        );

        jdbcTemplate.update(
                "DELETE FROM claim_number_counter WHERE company_id = ?",
                companyId
        );

        jdbcTemplate.update(
                "DELETE FROM imported_policy WHERE pol_no = ?",
                policyNumber
        );

        jdbcTemplate.update(
                "DELETE FROM app_user WHERE company_id = ?",
                companyId
        );

        jdbcTemplate.update(
                "DELETE FROM branch WHERE company_id = ?",
                companyId
        );

        jdbcTemplate.update(
                "DELETE FROM organisation WHERE company_id = ?",
                companyId
        );
    }

    @Test
    void twentyParallelRegistrationsGenerateTwentyConsecutiveNumbers()
            throws Exception {

        int registrationCount = 20;

        ExecutorService executor =
                Executors.newFixedThreadPool(registrationCount);

        CountDownLatch ready = new CountDownLatch(registrationCount);
        CountDownLatch start = new CountDownLatch(1);

        try {
            List<Future<String>> futures = new ArrayList<>();

            for (int i = 0; i < registrationCount; i++) {
                futures.add(executor.submit(() -> {
                    ready.countDown();

                    if (!start.await(15, TimeUnit.SECONDS)) {
                        throw new IllegalStateException(
                                "Timed out waiting for concurrent start"
                        );
                    }

                    Claim claim = createClaim();

                    Claim saved = registrationService.registerClaim(
                            sessionUser,
                            claim
                    );

                    return saved.getClaimNumber();
                }));
            }

            assertTrue(
                    ready.await(15, TimeUnit.SECONDS),
                    "All registration threads should be ready"
            );

            start.countDown();

            List<String> claimNumbers = new ArrayList<>();

            for (Future<String> future : futures) {
                claimNumbers.add(future.get(60, TimeUnit.SECONDS));
            }

            Set<String> uniqueNumbers = new HashSet<>(claimNumbers);

            assertEquals(
                    registrationCount,
                    uniqueNumbers.size(),
                    "Duplicate claim numbers were generated"
            );

            List<Integer> sequences = claimNumbers.stream()
                    .map(number -> Integer.parseInt(
                            number.substring(number.lastIndexOf('-') + 1)
                    ))
                    .sorted()
                    .toList();

            for (int i = 0; i < registrationCount; i++) {
                assertEquals(
                        i + 1,
                        sequences.get(i),
                        "Claim numbers must be consecutive without gaps"
                );
            }

            Integer databaseCount = jdbcTemplate.queryForObject(
                    """
                    SELECT COUNT(*)
                    FROM claim
                    WHERE company_id = ?
                      AND branch_id = ?
                    """,
                    Integer.class,
                    companyId,
                    branchId
            );

            assertEquals(registrationCount, databaseCount);

        } finally {
            start.countDown();
            executor.shutdownNow();
            executor.awaitTermination(15, TimeUnit.SECONDS);
        }
    }

    @Test
    void failedRegistrationDoesNotConsumeClaimNumber() {

        Claim invalidClaim = createClaim();

        // The database column vehicle_reg_no allows only 40 characters.
        // This causes the claim INSERT to fail after counter allocation.
        invalidClaim.setVehicleRegNo("A".repeat(41));

        assertThrows(
                RuntimeException.class,
                () -> registrationService.registerClaim(
                        sessionUser,
                        invalidClaim
                ),
                "Invalid claim insert should fail"
        );

        // The failed transaction must roll back the counter increment.
        Claim validClaim = registrationService.registerClaim(
                sessionUser,
                createClaim()
        );

        assertTrue(
                validClaim.getClaimNumber().endsWith("-0001"),
                "Failed registration must not consume the first number"
        );
    }

    @Test
    void differentBranchesMaintainIndependentClaimNumberSequences() {

        Long secondBranchId = jdbcTemplate.queryForObject(
                """
                INSERT INTO branch
                    (company_id, branch_code, branch_name)
                VALUES (?, ?, ?)
                RETURNING branch_id
                """,
                Long.class,
                companyId,
                "TST2",
                "Second Test Branch"
        );

        Long secondUserId = jdbcTemplate.queryForObject(
                """
                INSERT INTO app_user
                    (company_id, branch_id, full_name, email)
                VALUES (?, ?, ?, ?)
                RETURNING user_id
                """,
                Long.class,
                companyId,
                secondBranchId,
                "Second Integration User",
                "second-" + UUID.randomUUID() + "@example.com"
        );

        AuthService.SessionUser secondSession =
                new AuthService.SessionUser(secondUserId, companyId);

        Claim firstBranchClaim = registrationService.registerClaim(
                sessionUser,
                createClaim()
        );

        Claim secondBranchClaim = registrationService.registerClaim(
                secondSession,
                createClaim()
        );

        Claim firstBranchSecondClaim = registrationService.registerClaim(
                sessionUser,
                createClaim()
        );

        assertTrue(firstBranchClaim.getClaimNumber().startsWith("TST-"));
        assertTrue(secondBranchClaim.getClaimNumber().startsWith("TST2-"));

        assertTrue(firstBranchClaim.getClaimNumber().endsWith("-0001"));
        assertTrue(secondBranchClaim.getClaimNumber().endsWith("-0001"));
        assertTrue(firstBranchSecondClaim.getClaimNumber().endsWith("-0002"));
    }

    private Claim createClaim() {
        Claim claim = new Claim();

        claim.setPolicyNumber(policyNumber);
        claim.setVehicleRegNo("MH01AB1234");
        claim.setDateOfLoss(
                LocalDate.now(ZoneId.of("Asia/Kolkata"))
        );
        claim.setIdvAmount(new BigDecimal("500000.00"));

        return claim;
    }
}
