package com.sahyadri.claimflow.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import com.sahyadri.claimflow.entity.Claim;
import com.sahyadri.claimflow.entity.ClaimDocument;
import com.sahyadri.claimflow.repository.ClaimRepository;
import com.sahyadri.claimflow.repository.DocumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

class DocumentServiceTest {

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x11, 0x22};
    private static final byte[] PNG = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x33};
    private static final byte[] PDF = {0x25, 0x50, 0x44, 0x46, 0x2D, 0x31, 0x2E, 0x34}; // "%PDF-1.4"
    private static final byte[] NOT_A_DOC = "plain text, not a document".getBytes();

    private ClaimRepository claimRepository;
    private DocumentRepository documentRepository;
    private DocumentService documentService;

    private static final Long CLAIM_ID = 500L;
    private static final Long COMPANY = 7L;

    @BeforeEach
    void setUp() {
        claimRepository = mock(ClaimRepository.class);
        documentRepository = mock(DocumentRepository.class);
        documentService = new DocumentService(claimRepository, documentRepository);

        Claim claim = new Claim();
        claim.setClaimId(CLAIM_ID);
        claim.setCompanyId(COMPANY);
        claim.setClaimType("OWN_DAMAGE");
        when(claimRepository.findByClaimIdAndCompanyId(CLAIM_ID, COMPANY)).thenReturn(Optional.of(claim));
        when(documentRepository.save(any(ClaimDocument.class))).thenAnswer(call -> call.getArgument(0));
    }

    private MockMultipartFile fileOf(byte[] bytes, String name) {
        return new MockMultipartFile("file", name, "application/octet-stream", bytes);
    }

    @Test
    void acceptsJpegPngAndPdfUnderTheLimit() {
        assertEquals("image/jpeg",
                documentService.upload(CLAIM_ID, COMPANY, 1L, DocType.DAMAGE_PHOTO, fileOf(JPEG, "a.jpg")).getContentType());
        assertEquals("image/png",
                documentService.upload(CLAIM_ID, COMPANY, 1L, DocType.DAMAGE_PHOTO, fileOf(PNG, "a.png")).getContentType());
        assertEquals("application/pdf",
                documentService.upload(CLAIM_ID, COMPANY, 1L, DocType.REPAIR_BILL, fileOf(PDF, "b.pdf")).getContentType());
    }

    @Test
    void refusesWrongTypeEvenWithFakeExtension() {
        // A text file renamed to .pdf must still fail — the check is on content, not name.
        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> documentService.upload(CLAIM_ID, COMPANY, 1L, DocType.RC, fileOf(NOT_A_DOC, "fake.pdf")));
        assertEquals(HttpStatus.UNSUPPORTED_MEDIA_TYPE, e.getStatusCode());
    }

    @Test
    void refusesFileOverTenMegabytes() {
        byte[] tooBig = new byte[(int) DocumentService.MAX_FILE_BYTES + 1];
        tooBig[0] = (byte) 0xFF; tooBig[1] = (byte) 0xD8; tooBig[2] = (byte) 0xFF; // looks like JPEG
        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> documentService.upload(CLAIM_ID, COMPANY, 1L, DocType.DAMAGE_PHOTO, fileOf(tooBig, "big.jpg")));
        assertEquals(HttpStatus.PAYLOAD_TOO_LARGE, e.getStatusCode());
    }

    @Test
    void refusesEmptyFile() {
        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> documentService.upload(CLAIM_ID, COMPANY, 1L, DocType.RC, fileOf(new byte[0], "e.png")));
        assertEquals(HttpStatus.BAD_REQUEST, e.getStatusCode());
    }

    @Test
    void uploadForOtherCompanysClaimIsNotFound() {
        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> documentService.upload(CLAIM_ID, 999L, 1L, DocType.RC, fileOf(PDF, "r.pdf")));
        assertEquals(HttpStatus.NOT_FOUND, e.getStatusCode());
    }

    @Test
    void missingDocsListsEachUnverifiedRequiredType() {
        when(documentRepository.existsByClaimIdAndDocTypeAndVerifiedTrue(CLAIM_ID, "DRIVING_LICENCE"))
                .thenReturn(true);
        when(documentRepository.existsByClaimIdAndDocTypeAndVerifiedTrue(CLAIM_ID, "RC"))
                .thenReturn(false);
        assertEquals(List.of(DocType.RC), documentService.missingRequiredDocs(CLAIM_ID, COMPANY));
    }

    @Test
    void missingDocsEmptyWhenAllRequiredTypesVerified() {
        when(documentRepository.existsByClaimIdAndDocTypeAndVerifiedTrue(any(), any()))
                .thenReturn(true);
        assertTrue(documentService.missingRequiredDocs(CLAIM_ID, COMPANY).isEmpty());
    }
}