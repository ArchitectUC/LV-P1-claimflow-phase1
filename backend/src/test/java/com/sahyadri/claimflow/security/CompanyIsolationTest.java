package com.sahyadri.claimflow.security;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Optional;

import com.sahyadri.claimflow.controller.AuthAndClaimsController;
import com.sahyadri.claimflow.entity.Claim;
import com.sahyadri.claimflow.repository.ClaimRepository;
import com.sahyadri.claimflow.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;
import com.sahyadri.claimflow.service.ClaimRegistrationService;

@WebMvcTest(AuthAndClaimsController.class)
@Import(SecurityConfig.class)
class CompanyIsolationTest {

    private static final long COMPANY_A = 1L;
    private static final long COMPANY_B = 2L;
    private static final long CLAIM_OF_B = 99L;
    private static final String TOKEN_A = "Bearer token-a";
    private static final String TOKEN_B = "Bearer token-b";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AuthService authService;

    @MockBean
    private ClaimRepository claimRepository;

    @MockBean
    private ClaimRegistrationService claimRegistrationService;

    @BeforeEach
    void setUp() {
        when(authService.resolveSession(TOKEN_A)).thenReturn(new AuthService.SessionUser(10L, COMPANY_A));
        when(authService.resolveSession(TOKEN_B)).thenReturn(new AuthService.SessionUser(20L, COMPANY_B));

        Claim claimOfB = new Claim();
        claimOfB.setClaimId(CLAIM_OF_B);
        claimOfB.setCompanyId(COMPANY_B);
        claimOfB.setPolicyNumber("POL-B-1");
        when(claimRepository.findAllByCompanyIdOrderByClaimIdDesc(COMPANY_B)).thenReturn(List.of(claimOfB));
        when(claimRepository.findByClaimIdAndCompanyId(CLAIM_OF_B, COMPANY_B)).thenReturn(Optional.of(claimOfB));
    }

    @Test
    void noTokenIsRejected() throws Exception {
        mockMvc.perform(get("/api/claims")).andExpect(status().isUnauthorized());
    }

    @Test
    void invalidTokenIsRejected() throws Exception {
        when(authService.resolveSession("Bearer made-up"))
                .thenThrow(new ResponseStatusException(HttpStatus.UNAUTHORIZED));

        mockMvc.perform(get("/api/claims").header("Authorization", "Bearer made-up"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void companyBReadsItsOwnClaim() throws Exception {
        mockMvc.perform(get("/api/claims/" + CLAIM_OF_B).header("Authorization", TOKEN_B))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.policyNumber").value("POL-B-1"));
    }

    @Test
    void companyACannotReadCompanyBClaim() throws Exception {
        mockMvc.perform(get("/api/claims/" + CLAIM_OF_B).header("Authorization", TOKEN_A))
                .andExpect(status().isNotFound());
    }

    @Test
    void companyAListNeverContainsCompanyBClaims() throws Exception {
        mockMvc.perform(get("/api/claims").header("Authorization", TOKEN_A))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        verify(claimRepository, never()).findAllByCompanyIdOrderByClaimIdDesc(COMPANY_B);
    }
}