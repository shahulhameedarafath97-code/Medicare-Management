package com.mednexus.healthcare.patient;

import com.mednexus.healthcare.common.ApiResponse;
import com.mednexus.healthcare.security.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class PatientController {

    private final PatientService patientService;

    public PatientController(PatientService patientService) {
        this.patientService = patientService;
    }

    @GetMapping("/patient/profile")
    @PreAuthorize("hasRole('PATIENT')")
    public ApiResponse<Patient> myProfile(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(patientService.getMyProfile(principal));
    }

    @PutMapping("/patient/profile")
    @PreAuthorize("hasRole('PATIENT')")
    public ApiResponse<Patient> updateProfile(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody PatientService.UpdatePatientContactRequest req
    ) {
        return ApiResponse.ok("Contact information updated", patientService.updateMyContactInfo(principal, req));
    }

    @GetMapping("/patient/hospitals")
    @PreAuthorize("hasRole('PATIENT')")
    public ApiResponse<List<Map<String, Object>>> myHospitals(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(patientService.listMyRegisteredHospitals(principal));
    }

    @GetMapping("/patient/consents")
    @PreAuthorize("hasRole('PATIENT')")
    public ApiResponse<List<Map<String, Object>>> listConsents(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(patientService.listMyConsents(principal));
    }

    @PostMapping("/patient/consents")
    @PreAuthorize("hasRole('PATIENT')")
    public ApiResponse<PatientConsent> grantConsent(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody PatientService.ConsentRequest req
    ) {
        return ApiResponse.ok("Consent updated", patientService.grantOrUpdateConsent(principal, req));
    }

    @PostMapping("/patient/consents/{consentId}/revoke")
    @PreAuthorize("hasRole('PATIENT')")
    public ApiResponse<PatientConsent> revokeConsent(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID consentId
    ) {
        return ApiResponse.ok("Consent revoked", patientService.revokeConsent(principal, consentId));
    }

    // Hospital Reception & Staff Patient Management
    @GetMapping("/hospital/patients")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','RECEPTIONIST','DOCTOR','NURSE','LAB_ADMIN','LAB_TECHNICIAN','RADIOLOGY_ADMIN','RADIOLOGY_TECHNICIAN','PHARMACIST')")
    public ApiResponse<List<Map<String, Object>>> listHospitalPatients(@RequestParam(required = false) String query) {
        return ApiResponse.ok(patientService.listHospitalPatients(query));
    }

    @GetMapping("/hospital/patients/lookup")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','RECEPTIONIST','DOCTOR','NURSE')")
    public ApiResponse<Patient> lookupGlobalPatient(@RequestParam String query) {
        return ApiResponse.ok(patientService.lookupGlobalPatientForHospital(query));
    }

    @PostMapping("/hospital/patients/register")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','RECEPTIONIST')")
    public ApiResponse<Map<String, Object>> registerAtHospital(
            @Valid @RequestBody PatientService.ReceptionRegisterPatientRequest req
    ) {
        return ApiResponse.ok("Patient registered at hospital", patientService.registerOrLinkHospitalPatient(req));
    }
}
