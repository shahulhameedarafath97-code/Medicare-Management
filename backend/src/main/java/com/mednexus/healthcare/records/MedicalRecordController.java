package com.mednexus.healthcare.records;

import com.mednexus.healthcare.clinical.ConsultationRepository;
import com.mednexus.healthcare.clinical.PrescriptionRepository;
import com.mednexus.healthcare.common.ApiResponse;
import com.mednexus.healthcare.common.ResourceNotFoundException;
import com.mednexus.healthcare.lab.LabReportRepository;
import com.mednexus.healthcare.patient.Patient;
import com.mednexus.healthcare.patient.PatientRepository;
import com.mednexus.healthcare.scan.ScanReportRepository;
import com.mednexus.healthcare.security.TenantAccessService;
import com.mednexus.healthcare.security.UserPrincipal;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;

@RestController
@RequestMapping("/api/v1")
public class MedicalRecordController {

    private final MedicalRecordAccessService accessService;
    private final MedicalRecordRepository recordRepository;
    private final MedicalDocumentRepository documentRepository;
    private final DocumentStorageService storageService;
    private final PatientRepository patientRepository;
    private final ConsultationRepository consultationRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final LabReportRepository labReportRepository;
    private final ScanReportRepository scanReportRepository;
    private final TenantAccessService tenantAccessService;

    public MedicalRecordController(
            MedicalRecordAccessService accessService,
            MedicalRecordRepository recordRepository,
            MedicalDocumentRepository documentRepository,
            DocumentStorageService storageService,
            PatientRepository patientRepository,
            ConsultationRepository consultationRepository,
            PrescriptionRepository prescriptionRepository,
            LabReportRepository labReportRepository,
            ScanReportRepository scanReportRepository,
            TenantAccessService tenantAccessService
    ) {
        this.accessService = accessService;
        this.recordRepository = recordRepository;
        this.documentRepository = documentRepository;
        this.storageService = storageService;
        this.patientRepository = patientRepository;
        this.consultationRepository = consultationRepository;
        this.prescriptionRepository = prescriptionRepository;
        this.labReportRepository = labReportRepository;
        this.scanReportRepository = scanReportRepository;
        this.tenantAccessService = tenantAccessService;
    }

    @GetMapping("/hospital/patients/{patientId}/records")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','DOCTOR','NURSE')")
    public ApiResponse<Map<String, Object>> getAuthorizedPatientHistory(@PathVariable UUID patientId) {
        return ApiResponse.ok(accessService.getAuthorizedPatientHistoryForHospital(patientId));
    }

    @GetMapping("/patient/records")
    @PreAuthorize("hasRole('PATIENT')")
    public ApiResponse<Map<String, Object>> getMyMedicalRecords(@AuthenticationPrincipal UserPrincipal principal) {
        Patient patient = patientRepository.findById(principal.getPatientId())
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found"));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("patient", patient);
        result.put("timeline", recordRepository.findByPatientIdOrderByCreatedAtDesc(patient.getId()));
        result.put("consultations", consultationRepository.findByPatientIdOrderByCreatedAtDesc(patient.getId()));
        result.put("prescriptions", prescriptionRepository.findByPatientIdOrderByCreatedAtDesc(patient.getId()));
        result.put("labReports", labReportRepository.findByPatientIdAndStatusOrderByPublishedAtDesc(patient.getId(), "PUBLISHED"));
        result.put("scanReports", scanReportRepository.findByPatientIdAndStatusOrderByPublishedAtDesc(patient.getId(), "PUBLISHED"));
        result.put("documents", documentRepository.findByPatientIdOrderByCreatedAtDesc(patient.getId()));
        return ApiResponse.ok(result);
    }

    @PostMapping(value = "/hospital/patients/{patientId}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','DOCTOR','NURSE','LAB_TECHNICIAN','RADIOLOGY_TECHNICIAN')")
    public ApiResponse<MedicalDocument> uploadDocument(
            @PathVariable UUID patientId,
            @RequestParam String documentType,
            @RequestPart MultipartFile file,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        UUID hospitalId = tenantAccessService.requireCurrentHospitalId();
        String key = storageService.store(hospitalId, patientId, file);
        MedicalDocument doc = new MedicalDocument();
        doc.setHospitalId(hospitalId);
        doc.setPatientId(patientId);
        doc.setFileName(file.getOriginalFilename() != null ? file.getOriginalFilename() : "document");
        doc.setContentType(file.getContentType() != null ? file.getContentType() : "application/octet-stream");
        doc.setFileSizeBytes(file.getSize());
        doc.setStorageKey(key);
        doc.setDocumentType(documentType.toUpperCase());
        doc.setUploadedByUserId(principal.getUserId());
        return ApiResponse.ok("Document uploaded", documentRepository.save(doc));
    }

    @GetMapping("/documents/{documentId}/download")
    @PreAuthorize("hasAnyRole('PATIENT','HOSPITAL_ADMIN','DOCTOR','NURSE','LAB_ADMIN','LAB_TECHNICIAN','RADIOLOGY_ADMIN','RADIOLOGY_TECHNICIAN')")
    public ResponseEntity<byte[]> downloadDocument(
            @PathVariable UUID documentId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        MedicalDocument doc = documentRepository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found"));
        accessService.assertCanReadHospitalScopedOrSharedRecord(
                doc.getHospitalId(), doc.getPatientId(), "MEDICAL_HISTORY", principal);
        byte[] bytes = storageService.load(doc.getStorageKey());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + doc.getFileName() + "\"")
                .contentType(MediaType.parseMediaType(doc.getContentType()))
                .body(bytes);
    }
}
