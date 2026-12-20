package com.sahyadri.claimflow.document;

import java.time.OffsetDateTime;
import java.util.List;

import com.sahyadri.claimflow.entity.ClaimDocument;
import com.sahyadri.claimflow.service.AuthService;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

// Excluded in loader modes, which run headless without the web/login slice.
@RestController
@Profile("!loader & !loader-check")
@RequestMapping("/api")
public class DocumentController {

    private final DocumentService documentService;

    public DocumentController(DocumentService documentService) {
        this.documentService = documentService;
    }

    /** Metadata only — the file bytes never leave the server in a JSON response. */
    public record DocumentMeta(Long documentId, String docType, String fileName,
                               String contentType, Long sizeBytes, Boolean verified,
                               OffsetDateTime uploadedAt) {
        static DocumentMeta of(ClaimDocument d) {
            return new DocumentMeta(d.getDocumentId(), d.getDocType(), d.getFileName(),
                    d.getContentType(), d.getSizeBytes(), d.getVerified(), d.getUploadedAt());
        }
    }

    @PostMapping(path = "/claims/{claimId}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public DocumentMeta upload(
            @PathVariable Long claimId,
            @RequestParam("docType") DocType docType,
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal AuthService.SessionUser user
    ) {
        return DocumentMeta.of(documentService.upload(claimId, user.companyId(), user.userId(), docType, file));
    }

    @GetMapping("/claims/{claimId}/documents")
    public List<DocumentMeta> list(
            @PathVariable Long claimId,
            @AuthenticationPrincipal AuthService.SessionUser user
    ) {
        return documentService.list(claimId, user.companyId()).stream().map(DocumentMeta::of).toList();
    }

    @PostMapping("/documents/{documentId}/verify")
    public DocumentMeta verify(
            @PathVariable Long documentId,
            @AuthenticationPrincipal AuthService.SessionUser user
    ) {
        return DocumentMeta.of(documentService.verify(documentId, user.companyId(), user.userId()));
    }
}


