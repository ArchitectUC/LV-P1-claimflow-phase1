package com.sahyadri.claimflow.calculation;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.sahyadri.claimflow.entity.Claim;
import com.sahyadri.claimflow.repository.ClaimRepository;
import com.sahyadri.claimflow.security.SecurityConfig;
import com.sahyadri.claimflow.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Review case 1 through the HTTP endpoint. */
@WebMvcTest(AssessmentController.class)
@Import({SecurityConfig.class, AssessmentService.class})
class AssessmentControllerTest {

    private static final String BODY = """
            {"vehicleClass":"PRIVATE_CAR","engineCc":1500,"lines":[
              {"description":"Front bumper","type":"PART","material":"PLASTIC","claimedAmount":6400},
              {"description":"Bonnet","type":"PART","material":"METAL","claimedAmount":11800},
              {"description":"Windscreen","type":"PART","material":"GLASS","claimedAmount":7250},
              {"description":"Labour","type":"LABOUR","claimedAmount":4500}]}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AuthService authService;

    @MockBean
    private ClaimRepository claimRepository;

    @MockBean
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        when(authService.resolveSession("Bearer a")).thenReturn(new AuthService.SessionUser(7L, 1L));
        when(authService.resolveSession("Bearer b")).thenReturn(new AuthService.SessionUser(8L, 2L));

        Claim claim = new Claim();
        claim.setPolicyNumber("POL-1");
        claim.setDateOfLoss(LocalDate.of(2026, 12, 10));
        claim.setCurrentStage("INSPECTED");
        when(claimRepository.findByClaimIdAndCompanyId(50L, 1L)).thenReturn(Optional.of(claim));
        when(jdbcTemplate.queryForList(anyString(), eq((Object) "POL-1")))
                .thenReturn(List.of(Map.of("idv", "4,12,000", "mfg_yr", "2024", "addon", "")));
    }

    private MockHttpServletRequestBuilder calculate(String token) {
        return post("/api/claims/50/assessment/calculate")
                .header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(BODY);
    }

    @Test
    void returnsAPayableAmountForEachLineAndTheTotal() throws Exception {
        mockMvc.perform(calculate("Bearer a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lines[0].payableAmount").value(3200.0))
                .andExpect(jsonPath("$.lines[1].payableAmount").value(10030.0))
                .andExpect(jsonPath("$.lines[2].payableAmount").value(7250.0))
                .andExpect(jsonPath("$.lines[3].payableAmount").value(4500.0))
                .andExpect(jsonPath("$.amountPayable").value(23980));
    }

    @Test
    void anotherCompanyGetsNotFound() throws Exception {
        mockMvc.perform(calculate("Bearer b")).andExpect(status().isNotFound());
    }
}
