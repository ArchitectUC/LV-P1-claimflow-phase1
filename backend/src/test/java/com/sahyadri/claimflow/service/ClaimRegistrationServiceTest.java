
package com.sahyadri.claimflow.service;

import com.sahyadri.claimflow.entity.AppUser;
import com.sahyadri.claimflow.entity.Claim;
import com.sahyadri.claimflow.repository.AppUserRepository;
import com.sahyadri.claimflow.repository.ClaimRepository;
import com.sahyadri.claimflow.repository.StageHistoryRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ClaimRegistrationServiceTest {

    private JdbcTemplate jdbcTemplate;
    private ClaimRepository claimRepository;
    private AppUserRepository appUserRepository;
    private StageHistoryRepository stageHistoryRepository;
    private ClaimNumberService claimNumberService;
    private ClaimRegistrationService service;

    private AppUser user;
    private AuthService.SessionUser sessionUser;

    @BeforeEach
    void setUp() {
        jdbcTemplate = mock(JdbcTemplate.class);
        claimRepository = mock(ClaimRepository.class);
        appUserRepository = mock(AppUserRepository.class);
        stageHistoryRepository = mock(StageHistoryRepository.class);
        claimNumberService = mock(ClaimNumberService.class);

        service = new ClaimRegistrationService(
                jdbcTemplate,
                claimRepository,
                appUserRepository,
                stageHistoryRepository,
                claimNumberService
        );

        user = new AppUser();
        user.setUserId(10L);
        user.setCompanyId(30L);
        user.setBranchId(20L);
        user.setIsActive(true);

        sessionUser = new AuthService.SessionUser(10L, 30L);

        when(appUserRepository.findById(10L))
                .thenReturn(Optional.of(user));

        when(jdbcTemplate.queryForObject(
                anyString(), eq(String.class), eq(20L), eq(30L)))
                .thenReturn("MUM");

        when(claimNumberService.generateNextClaimNumber(
                eq(20L), eq(30L), eq("MUM"), anyInt()))
                .thenReturn("MUM-2026-0001");
    }

    @Test
    void registersClaimWhenCoverIsInForceOnDateOfLoss() {
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class)))
                .thenReturn(List.of(Map.of(
                        "start_dt", "01-12-2026",
                        "end_dt", "31-12-2026"
                )));

        Claim claim = createClaim(LocalDate.of(2026, 12, 15));

        when(claimRepository.save(claim)).thenAnswer(invocation -> {
            claim.setClaimId(100L);
            return claim;
        });

        Claim result = service.registerClaim(sessionUser, claim);

        assertSame(claim, result);
        assertEquals("MUM-2026-0001", result.getClaimNumber());
        assertEquals(20L, result.getBranchId());
        assertEquals(30L, result.getCompanyId());
        assertEquals("REGISTERED", result.getCurrentStage());

        verify(claimRepository).save(claim);
        verify(stageHistoryRepository).save(any());
        verify(claimNumberService).generateNextClaimNumber(
                eq(20L), eq(30L), eq("MUM"), anyInt());
    }

    @Test
    void refusesClaimWhenCoverIsNotInForceOnDateOfLoss() {
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class)))
                .thenReturn(List.of(Map.of(
                        "start_dt", "01-12-2026",
                        "end_dt", "31-12-2026"
                )));

        Claim claim = createClaim(LocalDate.of(2027, 1, 1));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.registerClaim(sessionUser, claim)
        );

        assertEquals(
                "Policy cover is not in force on the date of loss",
                exception.getMessage()
        );

        verify(claimRepository, never()).save(any());
        verify(claimNumberService, never())
                .generateNextClaimNumber(any(), any(), anyString(), anyInt());
    }

    @Test
    void refusesRegistrationWhenPolicyDoesNotExist() {
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class)))
                .thenReturn(List.of());

        Claim claim = createClaim(LocalDate.of(2026, 12, 15));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.registerClaim(sessionUser, claim)
        );

        assertEquals("Policy not found", exception.getMessage());
        verify(claimRepository, never()).save(any());
    }

    @Test
    void refusesRegistrationWhenSessionIsMissing() {
        Claim claim = createClaim(LocalDate.of(2026, 12, 15));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.registerClaim(null, claim)
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
        verify(claimRepository, never()).save(any());
    }

    @Test
    void refusesRegistrationWhenUserIsInactive() {
        user.setIsActive(false);

        Claim claim = createClaim(LocalDate.of(2026, 12, 15));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.registerClaim(sessionUser, claim)
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        verify(claimRepository, never()).save(any());
    }

    private Claim createClaim(LocalDate dateOfLoss) {
        Claim claim = new Claim();
        claim.setPolicyNumber("TEST-POLICY-001");
        claim.setVehicleRegNo("MH01AB1234");
        claim.setDateOfLoss(dateOfLoss);
        claim.setIdvAmount(new java.math.BigDecimal("500000"));
        return claim;
    }
}
