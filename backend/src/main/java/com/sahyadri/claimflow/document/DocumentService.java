package com.sahyadri.claimflow.document;

import java.io.IOException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.sahyadri.claimflow.entity.Claim;
import com.sahyadri.claimflow.entity.ClaimDocument;
import com.sahyadri.claimflow.repository.ClaimRepository;
import com.sahyadri.claimflow.repository.DocumentRepository;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

// Excluded in loader modes, which run headless without the web/login slice.
@Service
@Profile("!loader & !loader-check")
public class DocumentService {

    /** Design document: max 10 MB per file. */
    public static final long MAX_FILE_BYTES = 10L * 1024 * 1024;

    /**
     * Server-side type check by magic bytes (file signature), never by filename
     * or client-supplied Content-Type — both can be faked.
     */
    private static final Map<String, byte[]> SIGNATURES = Map.of(
            "image/jpeg", new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF},
            "image/png", new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A},
            "application/pdf", new byte[]{0x25, 0x50, 0x44, 0x46});

    private final ClaimRepository claimRepository;
    private final DocumentRepository documentRepository;

    public DocumentService(ClaimRepository claimRepository, DocumentRepository documentRepository) {
        this.claimRepository = claimRepository;
        this.documentRepository = documentRepository;
    }

    /** Required-document list per claim type (docs/document-uploads.md). */
    public List<DocType> requiredDocTypes(String claimType) {
        return switch (claimType == null ? "" : claimType) {
            case "OWN_DAMAGE" -> List.of(DocType.DRIVING_LICENCE, DocType.RC);
            default -> List.of();
        };
    }

    /** Required types with no verified document yet — used by the stage gate. */
    public List<DocType> missingRequiredDocs(Long claimId, Long companyId) {
        Claim claim = claimRepository.findByClaimIdAndCompanyId(claimId, companyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Claim not found"));
        List<DocType> missing = new ArrayList<>();
        for (DocType type : requiredDocTypes(claim.getClaimType())) {
            if (!documentRepository.existsByClaimIdAndDocTypeAndVerifiedTrue(claimId, type.name())) {
                missing.add(type);
            }
        }
        return missing;
    }

    @Transactional
    public ClaimDocument upload(Long claimId, Long companyId, Long userId, DocType docType, MultipartFile file) {
        claimRepository.findByClaimIdAndCompanyId(claimId, companyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Claim not found"));

        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File is required");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,
                    "File exceeds the 10 MB limit");
        }

        final byte[] data;
        try {
            data = file.getBytes();
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not read uploaded file");
        }
        String detectedType = sniffContentType(data);
        if (detectedType == null) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "Only JPEG, PNG and PDF files are accepted");
        }

        ClaimDocument doc = new ClaimDocument();
        doc.setCompanyId(companyId);
        doc.setClaimId(claimId);
        doc.setDocType(docType.name());
        doc.setFileName(file.getOriginalFilename() == null ? "file" : file.getOriginalFilename());
        doc.setContentType(detectedType);
        doc.setSizeBytes(file.getSize());
        doc.setFileData(data);
        doc.setUploadedByUserId(userId);
        doc.setVerified(false);
        doc.setUploadedAt(OffsetDateTime.now());
        return documentRepository.save(doc);
    }

    @Transactional
    public ClaimDocument verify(Long documentId, Long companyId, Long userId) {
        ClaimDocument doc = documentRepository.findByDocumentIdAndCompanyId(documentId, companyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found"));
        doc.setVerified(true);
        doc.setVerifiedByUserId(userId);
        doc.setVerifiedAt(OffsetDateTime.now());
        return documentRepository.save(doc);
    }

    public List<ClaimDocument> list(Long claimId, Long companyId) {
        claimRepository.findByClaimIdAndCompanyId(claimId, companyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Claim not found"));
        return documentRepository.findByClaimIdAndCompanyIdOrderByDocumentId(claimId, companyId);
    }

    private static String sniffContentType(byte[] data) {
        for (Map.Entry<String, byte[]> sig : SIGNATURES.entrySet()) {
            byte[] magic = sig.getValue();
            if (data.length >= magic.length) {
                boolean match = true;
                for (int i = 0; i < magic.length; i++) {
                    if (data[i] != magic[i]) { match = false; break; }
                }
                if (match) { return sig.getKey(); }
            }
        }
        return null;
    }
}

