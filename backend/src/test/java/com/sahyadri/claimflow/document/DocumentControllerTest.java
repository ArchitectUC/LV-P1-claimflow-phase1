package com.sahyadri.claimflow.document;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Optional;

import com.sahyadri.claimflow.entity.Claim;
import com.sahyadri.claimflow.entity.ClaimDocument;
import com.sahyadri.claimflow.repository.ClaimRepository;
import com.sahyadri.claimflow.repository.DocumentRepository;
import com.sahyadri.claimflow.security.SecurityConfig;
import com.sahyadri.claimflow.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(DocumentController.class)
@Import({SecurityConfig.class, DocumentService.class})
class DocumentControllerTest {

    private static final String TOKEN_A = "Bearer aaa";
    private static final Long COMPANY_A = 7L;
    private static final Long CLAIM_OF_A = 500L;
    private static final Long CLAIM_OF_B = 900L;

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x11, 0x22};
    private static final byte[] NOT_A_DOC = "plain text".getBytes();

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AuthService authService;
    @MockBean
    private ClaimRepository claimRepository;
    @MockBean
    private DocumentRepository documentRepository;

    private Claim claim;

    @BeforeEach
    void setUp() {
        when(authService.resolveSession(TOKEN_A)).thenReturn(new AuthService.SessionUser(10L, COMPANY_A));
        when(authService.resolveSession("Bearer bad"))
                .thenThrow(new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.UNAUTHORIZED));

        claim = new Claim();
        claim.setClaimId(CLAIM_OF_A);
        claim.setCompanyId(COMPANY_A);
        claim.setClaimType("OWN_DAMAGE");
        when(claimRepository.findByClaimIdAndCompanyId(CLAIM_OF_A, COMPANY_A)).thenReturn(Optional.of(claim));
        when(documentRepository.save(any(ClaimDocument.class))).thenAnswer(call -> call.getArgument(0));
    }

    private MockMultipartFile fileOf(byte[] bytes, String name) {
        return new MockMultipartFile("file", name, "application/octet-stream", bytes);
    }

    @Test
    void allowedTypeUnderLimitIsAccepted() throws Exception {
        mockMvc.perform(multipart("/api/claims/" + CLAIM_OF_A + "/documents")
                        .file(fileOf(JPEG, "photo.jpg"))
                        .param("docType", "DAMAGE_PHOTO")
                        .header("Authorization", TOKEN_A))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.docType").value("DAMAGE_PHOTO"))
                .andExpect(jsonPath("$.contentType").value("image/jpeg"))
                .andExpect(jsonPath("$.verified").value(false));
    }

    @Test
    void wrongTypeIsRefused() throws Exception {
        mockMvc.perform(multipart("/api/claims/" + CLAIM_OF_A + "/documents")
                        .file(fileOf(NOT_A_DOC, "fake.pdf"))
                        .param("docType", "RC")
                        .header("Authorization", TOKEN_A))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void oversizeFileIsRefused() throws Exception {
        byte[] tooBig = new byte[(int) DocumentService.MAX_FILE_BYTES + 1];
        mockMvc.perform(multipart("/api/claims/" + CLAIM_OF_A + "/documents")
                        .file(fileOf(tooBig, "big.jpg"))
                        .param("docType", "DAMAGE_PHOTO")
                        .header("Authorization", TOKEN_A))
                .andExpect(status().isPayloadTooLarge());
    }

    @Test
    void noTokenIsRejected() throws Exception {
        mockMvc.perform(multipart("/api/claims/" + CLAIM_OF_A + "/documents")
                        .file(fileOf(JPEG, "photo.jpg"))
                        .param("docType", "DAMAGE_PHOTO"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void otherCompanysClaimIsNotFound() throws Exception {
        mockMvc.perform(multipart("/api/claims/" + CLAIM_OF_B + "/documents")
                        .file(fileOf(JPEG, "photo.jpg"))
                        .param("docType", "DAMAGE_PHOTO")
                        .header("Authorization", TOKEN_A))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/claims/" + CLAIM_OF_B + "/documents")
                        .header("Authorization", TOKEN_A))
                .andExpect(status().isNotFound());
    }
}
