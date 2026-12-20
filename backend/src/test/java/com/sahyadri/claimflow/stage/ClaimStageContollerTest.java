package com.sahyadri.claimflow.stage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Optional;
import java.util.List;

import com.sahyadri.claimflow.entity.Claim;
import com.sahyadri.claimflow.entity.StageHistory;
import com.sahyadri.claimflow.repository.ClaimRepository;
import com.sahyadri.claimflow.repository.StageHistoryRepository;
import com.sahyadri.claimflow.security.SecurityConfig;
import com.sahyadri.claimflow.service.AuthService;
import com.sahyadri.claimflow.document.DocType;
import com.sahyadri.claimflow.document.DocumentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest(ClaimStageController.class)
@Import({SecurityConfig.class, ClaimStageService.class})
class ClaimStageControllerTest {

    private static final long COMPANY_A = 1L;
    private static final long COMPANY_B = 2L;
    private static final long USER_OF_A = 7L;
    private static final long CLAIM_OF_A = 50L;
    private static final String TOKEN_A = "Bearer token-a";
    private static final String TOKEN_B = "Bearer token-b";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AuthService authService;

    @MockBean
    private ClaimRepository claimRepository;

    @MockBean
    private StageHistoryRepository stageHistoryRepository;

    @MockBean
    private DocumentService documentService;

    private Claim claim;

    @BeforeEach
    void setUp() {
        when(authService.resolveSession(TOKEN_A)).thenReturn(new AuthService.SessionUser(USER_OF_A, COMPANY_A));
        when(authService.resolveSession(TOKEN_B)).thenReturn(new AuthService.SessionUser(8L, COMPANY_B));

        claim = new Claim();
        claim.setClaimId(CLAIM_OF_A);
        claim.setCompanyId(COMPANY_A);
        claim.setCurrentStage("REGISTERED");
        when(claimRepository.findByClaimIdAndCompanyId(CLAIM_OF_A, COMPANY_A)).thenReturn(Optional.of(claim));
        when(claimRepository.save(any(Claim.class))).thenAnswer(call -> call.getArgument(0));
    }

    private MockHttpServletRequestBuilder moveTo(String stage, String token) {
        return post("/api/claims/" + CLAIM_OF_A + "/stage")
                .header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"toStage\":\"" + stage + "\"}");
    }

    @Test
    void allowedMoveSucceedsAndStoresActorAndTime() throws Exception {
        mockMvc.perform(moveTo("SURVEY_ASSIGNED", TOKEN_A))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStage").value("SURVEY_ASSIGNED"));

        ArgumentCaptor<StageHistory> saved = ArgumentCaptor.forClass(StageHistory.class);
        verify(stageHistoryRepository).save(saved.capture());
        StageHistory history = saved.getValue();
        assertEquals(CLAIM_OF_A, history.getClaimId());
        assertEquals(COMPANY_A, history.getCompanyId());
        assertEquals("REGISTERED", history.getFromStage());
        assertEquals("SURVEY_ASSIGNED", history.getToStage());
        assertEquals(USER_OF_A, history.getChangedByUserId());
        assertNotNull(history.getChangedAt());
    }

    @Test
    void disallowedMoveReturnsErrorAndStageDoesNotChange() throws Exception {
        mockMvc.perform(moveTo("APPROVED", TOKEN_A))
                .andExpect(status().isConflict());

        assertEquals("REGISTERED", claim.getCurrentStage());
        verify(claimRepository, never()).save(any(Claim.class));
        verify(stageHistoryRepository, never()).save(any(StageHistory.class));
    }

    @Test
    void unknownStageNameIsABadRequest() throws Exception {
        mockMvc.perform(moveTo("NOT_A_STAGE", TOKEN_A))
                .andExpect(status().isBadRequest());

        assertEquals("REGISTERED", claim.getCurrentStage());
    }

    @Test
    void otherCompanyCannotMoveTheClaim() throws Exception {
        mockMvc.perform(moveTo("SURVEY_ASSIGNED", TOKEN_B))
                .andExpect(status().isNotFound());

        assertEquals("REGISTERED", claim.getCurrentStage());
        verify(stageHistoryRepository, never()).save(any(StageHistory.class));
    }

    @Test
    void noTokenIsRejected() throws Exception {
        mockMvc.perform(post("/api/claims/" + CLAIM_OF_A + "/stage")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"toStage\":\"SURVEY_ASSIGNED\"}"))
                .andExpect(status().isUnauthorized());
    }

        @Test
    void assessedToApprovedBlockedWhenRequiredDocsMissing() throws Exception {
        claim.setCurrentStage("ASSESSED");
        when(documentService.missingRequiredDocs(CLAIM_OF_A, COMPANY_A))
                .thenReturn(List.of(DocType.DRIVING_LICENCE, DocType.RC));

        mockMvc.perform(moveTo("APPROVED", TOKEN_A))
                .andExpect(status().isConflict());
        assertEquals("ASSESSED", claim.getCurrentStage());
        verify(stageHistoryRepository, never()).save(any(StageHistory.class));
    }

    @Test
    void assessedToApprovedSucceedsWhenAllRequiredDocsVerified() throws Exception {
        claim.setCurrentStage("ASSESSED");
        when(documentService.missingRequiredDocs(CLAIM_OF_A, COMPANY_A))
                .thenReturn(List.of());

        mockMvc.perform(moveTo("APPROVED", TOKEN_A))
                .andExpect(status().isOk());
        assertEquals("APPROVED", claim.getCurrentStage());
    }
}
