package com.sahyadri.claimflow.service;

import com.sahyadri.claimflow.entity.Claim;
import com.sahyadri.claimflow.repository.ClaimRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.Map;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ClaimRegistrationServiceTest {

    private JdbcTemplate jdbcTemplate;
    private ClaimRepository claimRepository;
    private ClaimRegistrationService service;

    @BeforeEach
    void setUp() {
        jdbcTemplate = mock(JdbcTemplate.class);
        claimRepository = mock(ClaimRepository.class);
        service = new ClaimRegistrationService(jdbcTemplate, claimRepository);
    }

    @Test
    void registersClaimWhenCoverIsInForceOnDateOfLoss() {
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class)))
                .thenReturn(List.of(Map.of("start_dt", "01-12-2026", "end_dt", "31-12-2026")));
        Claim claim = claim(LocalDate.of(2026, 12, 15));
        when(claimRepository.save(claim)).thenReturn(claim);

        Claim result = service.registerClaim(claim);

        assertSame(claim, result);
        verify(claimRepository).save(claim);
    }

    @Test
    void refusesClaimWhenCoverIsNotInForceOnDateOfLoss() {
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class)))
                .thenReturn(List.of(Map.of("start_dt", "01-12-2026", "end_dt", "31-12-2026")));
        Claim claim = claim(LocalDate.of(2027, 1, 1));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.registerClaim(claim));

        assertEquals("Policy cover is not in force on the date of loss", exception.getMessage());
        verify(claimRepository, never()).save(any(Claim.class));
    }

    private Claim claim(LocalDate dateOfLoss) {
        Claim claim = new Claim();
        claim.setPolicyNumber("TEST-POLICY-001");
        claim.setDateOfLoss(dateOfLoss);
        return claim;
    }
}
