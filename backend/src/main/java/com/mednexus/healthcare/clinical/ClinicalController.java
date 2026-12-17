package com.mednexus.healthcare.clinical;

import com.mednexus.healthcare.common.ApiResponse;
import com.mednexus.healthcare.records.MedicalRecord;
import com.mednexus.healthcare.security.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class ClinicalController {

    private final ClinicalService clinicalService;

    public ClinicalController(ClinicalService clinicalService) {
        this.clinicalService = clinicalService;
    }

    @GetMapping("/hospital/consultations")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','DOCTOR','NURSE')")
    public ApiResponse<List<Consultation>> listConsultations() {
        return ApiResponse.ok(clinicalService.listHospitalConsultations());
    }

    @PostMapping("/hospital/consultations")
    @PreAuthorize("hasAnyRole('DOCTOR','HOSPITAL_ADMIN')")
    public ApiResponse<Consultation> saveConsultation(
            @Valid @RequestBody ClinicalService.ConsultationRequest req,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok("Consultation saved", clinicalService.createOrUpdateConsultation(req, principal));
    }

    @PostMapping("/hospital/vitals")
    @PreAuthorize("hasAnyRole('NURSE','DOCTOR','HOSPITAL_ADMIN')")
    public ApiResponse<MedicalRecord> recordVitals(
            @Valid @RequestBody ClinicalService.VitalsUpdateRequest req,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok("Vitals recorded", clinicalService.recordVitals(req, principal));
    }

    @GetMapping("/hospital/prescriptions")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','DOCTOR','NURSE','PHARMACIST')")
    public ApiResponse<List<Prescription>> listHospitalPrescriptions() {
        return ApiResponse.ok(clinicalService.listHospitalPrescriptions());
    }

    @PostMapping("/hospital/prescriptions")
    @PreAuthorize("hasAnyRole('DOCTOR','HOSPITAL_ADMIN')")
    public ApiResponse<Prescription> createPrescription(
            @Valid @RequestBody ClinicalService.CreatePrescriptionRequest req,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok("Prescription finalized", clinicalService.createPrescription(req, principal));
    }

    @PutMapping("/hospital/prescriptions/{id}")
    @PreAuthorize("hasAnyRole('DOCTOR','HOSPITAL_ADMIN')")
    public ApiResponse<Void> attemptDirectModify(@PathVariable UUID id) {
        clinicalService.rejectDirectModification(id);
        return ApiResponse.ok("Checked", null);
    }

    @PostMapping("/hospital/prescriptions/{id}/amend")
    @PreAuthorize("hasAnyRole('DOCTOR','HOSPITAL_ADMIN')")
    public ApiResponse<Prescription> amendPrescription(
            @PathVariable UUID id,
            @Valid @RequestBody ClinicalService.AmendPrescriptionRequest req,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok("Prescription amended", clinicalService.amendPrescription(id, req, principal));
    }

    @GetMapping("/patient/prescriptions")
    @PreAuthorize("hasRole('PATIENT')")
    public ApiResponse<List<Prescription>> myPrescriptions(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(clinicalService.listPatientPrescriptions(principal));
    }

    @GetMapping("/prescriptions/{id}/pdf")
    @PreAuthorize("hasAnyRole('PATIENT','DOCTOR','NURSE','PHARMACIST','HOSPITAL_ADMIN')")
    public ResponseEntity<byte[]> downloadPrescriptionPdf(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        byte[] pdf = clinicalService.generatePrescriptionPdf(id, principal);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=prescription-" + id + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}
