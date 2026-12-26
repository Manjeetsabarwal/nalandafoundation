package com.shriya.backend.service;

import com.shriya.backend.dto.DocumentBatchResponse;
import com.shriya.backend.dto.DocumentResponse;
import com.shriya.backend.entity.DocumentBatch;
import com.shriya.backend.entity.DocumentRecord;
import com.shriya.backend.entity.StudentRegistration;
import com.shriya.backend.enums.DocumentStatus;
import com.shriya.backend.enums.DocumentType;
import com.shriya.backend.enums.PaymentStatus;
import com.shriya.backend.enums.RegistrationStatus;
import com.shriya.backend.repository.DocumentBatchRepository;
import com.shriya.backend.repository.DocumentRecordRepository;
import com.shriya.backend.repository.StudentRegistrationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DocumentService {
    private final DocumentRecordRepository documentRepository;
    private final DocumentBatchRepository batchRepository;
    private final StudentRegistrationRepository registrationRepository;
    private final PdfDocumentService pdfService;

    @Transactional
    public DocumentResponse generateAcceptance(Long userId) {
        return build(prepareRecord(validRegistration(userId), DocumentType.ACCEPTANCE_LETTER, false));
    }

    @Transactional
    public DocumentResponse regenerateAcceptance(Long userId) {
        return build(prepareRecord(validRegistration(userId), DocumentType.ACCEPTANCE_LETTER, true));
    }
    @Transactional
    public DocumentBatchResponse startCertificateBatch() {
        List<StudentRegistration> students = registrationRepository.findByStatus(RegistrationStatus.ACTIVE).stream()
                .filter(r -> r.getPaymentStatus() == PaymentStatus.PAID || r.getPaymentStatus() == PaymentStatus.NOT_REQUIRED)
                .limit(100000).toList();
        DocumentBatch batch = batchRepository.save(DocumentBatch.builder().batchType("CERTIFICATE").status("QUEUED").total(students.size()).processed(0).succeeded(0).failed(0).startedAt(LocalDateTime.now()).build());
        generateCertificatesAsync(batch.getId(), students.stream().map(StudentRegistration::getId).toList());
        return batchResponse(batch);
    }

    @Async
    public void generateCertificatesAsync(Long batchId, List<Long> ids) {
        DocumentBatch batch = batchRepository.findById(batchId).orElse(null); if (batch == null) return;
        batch.setStatus("PROCESSING"); batchRepository.save(batch);
        int processed = 0, succeeded = 0, failed = 0;
        for (int start = 0; start < ids.size(); start += 100) {
            for (Long id : ids.subList(start, Math.min(start + 100, ids.size()))) {
                processed++;
                try {
                    StudentRegistration registration = registrationRepository.findById(id).orElseThrow();
                    if (registration.getExpiresAt() != null && registration.getExpiresAt().isBefore(LocalDate.now())) throw new IllegalStateException("expired");
                    prepareRecord(registration, DocumentType.CERTIFICATE, false);
                    succeeded++;
                } catch (Exception ex) { failed++; }
                batch.setProcessed(processed); batch.setSucceeded(succeeded); batch.setFailed(failed); batchRepository.save(batch);
            }
        }
        batch.setStatus("COMPLETED"); batch.setFinishedAt(LocalDateTime.now()); batchRepository.save(batch);
    }

    @Transactional(readOnly = true)
    public List<DocumentResponse> myDocuments(Long userId) {
        StudentRegistration r = validRegistration(userId);
        return documentRepository.findByRegistrationIdOrderByCreatedAtDesc(r.getId()).stream().map(this::build).toList();
    }

    @Transactional
    public DocumentResponse verify(String id) {
        DocumentRecord record = documentRepository.findByDocumentId(id).orElseThrow(() -> new IllegalArgumentException("Document not found"));
        if (record.getExpiresAt() != null && record.getExpiresAt().isBefore(LocalDate.now())) { record.setStatus(DocumentStatus.EXPIRED); documentRepository.save(record); }
        return build(record);
    }

    @Transactional(readOnly = true)
    public byte[] render(String id) {
        DocumentRecord record = documentRepository.findByDocumentId(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found"));
        if (record.getStatus() == DocumentStatus.EXPIRED
                || (record.getExpiresAt() != null && record.getExpiresAt().isBefore(LocalDate.now()))) {
            throw new ResponseStatusException(HttpStatus.GONE, "Document verification window has expired");
        }
        try {
            return pdfService.render(record);
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not generate document PDF", ex);
        }
    }

    public DocumentBatchResponse batch(Long id) { return batchResponse(batchRepository.findById(id).orElseThrow()); }

    @Scheduled(cron = "0 15 0 * * *")
    @Transactional
    public void expireRecords() {
        LocalDate today = LocalDate.now();
        registrationRepository.findByStatus(RegistrationStatus.ACTIVE).stream().filter(r -> r.getExpiresAt() != null && r.getExpiresAt().isBefore(today)).forEach(r -> { r.setStatus(RegistrationStatus.EXPIRED); registrationRepository.save(r); });
        documentRepository.findAll().stream().filter(d -> d.getExpiresAt() != null && d.getExpiresAt().isBefore(today) && d.getStatus() != DocumentStatus.EXPIRED).forEach(d -> { d.setStatus(DocumentStatus.EXPIRED); documentRepository.save(d); });
    }

    private StudentRegistration validRegistration(Long userId) {
        StudentRegistration r = registrationRepository.findByUserId(userId).orElseThrow(() -> new IllegalArgumentException("Enrollment not found"));
        if (r.getStatus() == RegistrationStatus.EXPIRED) throw new IllegalStateException("Verification window expired");
        return r;
    }

    private DocumentRecord newRecord(StudentRegistration registration, DocumentType type) {
        LocalDate issued = LocalDate.now(); LocalDate expires = registration.getExpiresAt() == null ? issued.plusMonths(3) : registration.getExpiresAt();
        return DocumentRecord.builder().documentId((type == DocumentType.ACCEPTANCE_LETTER ? "ACC-" : "CERT-") + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase())
                .registration(registration).type(type).status(DocumentStatus.QUEUED).issuedAt(issued).expiresAt(expires).createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now()).build();
    }

    private DocumentRecord prepareRecord(StudentRegistration registration, DocumentType type, boolean regenerate) {
        DocumentRecord record = documentRepository.findByRegistrationIdAndType(registration.getId(), type)
                .orElseGet(() -> newRecord(registration, type));
        ensureDocumentDates(record, registration, regenerate);
        record.setStatus(DocumentStatus.COMPLETED);
        record.setErrorMessage(null);
        // PDFs are rendered only when downloaded; no generated file is retained on the server.
        record.setFilePath(null);
        record.setUpdatedAt(LocalDateTime.now());
        return documentRepository.save(record);
    }

    private void ensureDocumentDates(DocumentRecord record, StudentRegistration registration, boolean regenerate) {
        LocalDate today = LocalDate.now();
        if (regenerate || record.getIssuedAt() == null) record.setIssuedAt(today);
        if (regenerate || record.getExpiresAt() == null || record.getExpiresAt().isBefore(today)) {
            record.setExpiresAt(registration.getExpiresAt() == null ? record.getIssuedAt().plusMonths(3) : registration.getExpiresAt());
        }
    }

    private DocumentResponse build(DocumentRecord record) {
        StudentRegistration r = record.getRegistration();
        boolean available = record.getStatus() != DocumentStatus.EXPIRED && record.getExpiresAt() != null && !record.getExpiresAt().isBefore(LocalDate.now());
        String base = "/api/documents";
        return DocumentResponse.builder().documentId(record.getDocumentId()).type(record.getType().name()).status(record.getStatus().name()).studentName(r.getFullName())
                .registrationNumber(r.getRegistrationNumber()).organisation(r.getProgram().getProvider()).topic(r.getProgram().getTitle()).issuedAt(record.getIssuedAt()).expiresAt(record.getExpiresAt())
                .verificationUrl("/verify/" + record.getDocumentId()).downloadUrl(available ? base + "/download/" + record.getDocumentId() : null).build();
    }

    private DocumentBatchResponse batchResponse(DocumentBatch b) { return DocumentBatchResponse.builder().batchId(b.getId()).status(b.getStatus()).total(b.getTotal()).processed(b.getProcessed()).succeeded(b.getSucceeded()).failed(b.getFailed()).build(); }
}
