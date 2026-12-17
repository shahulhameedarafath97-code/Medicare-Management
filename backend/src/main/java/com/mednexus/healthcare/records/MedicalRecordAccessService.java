package com.mednexus.healthcare.records;

import com.mednexus.healthcare.clinical.Consultation;
import com.mednexus.healthcare.clinical.ConsultationRepository;
import com.mednexus.healthcare.clinical.Prescription;
import com.mednexus.healthcare.clinical.PrescriptionRepository;
import com.mednexus.healthcare.common.ForbiddenException;
import com.mednexus.healthcare.lab.LabReport;
import com.mednexus.healthcare.lab.LabReportRepository;
import com.mednexus.healthcare.patient.PatientConsent;
import com.mednexus.healthcare.patient.PatientConsentRepository;
import com.mednexus.healthcare.platform.AuditService;
import com.mednexus.healthcare.scan.ScanReport;
import com.mednexus.healthcare.scan.ScanReportRepository;
import com.mednexus.healthcare.security.TenantAccessService;
import com.mednexus.healthcare.security.UserPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class MedicalRecordAccessService {

    private final PatientConsentRepository consentRepository;
    private final MedicalRecordRepository medicalRecordRepository;
    private final ConsultationRepository consultationRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final LabReportRepository labReportRepository;
    private final ScanReportRepository scanReportRepository;
    private final TenantAccessService tenantAccessService;
    private final AuditService auditService;

    public MedicalRecordAccessService(
            PatientConsentRepository consentRepository,
            MedicalRecordRepository medicalRecordRepository,
            ConsultationRepository consultationRepository,
            PrescriptionRepository prescriptionRepository,
            LabReportRepository labReportRepository,
            ScanReportRepository scanReportRepository,
            TenantAccessService tenantAccessService,
            AuditService auditService
    ) {
        this.consentRepository = consentRepository;
        this.medicalRecordRepository = medicalRecordRepository;
        this.consultationRepository = consultationRepository;
        this.prescriptionRepository = prescriptionRepository;
        this.labReportRepository = labReportRepository;
        this.scanReportRepository = scanReportRepository;
        this.tenantAccessService = tenantAccessService;
        this.auditService = auditService;
    }

    @Transactional
    public Map<String, Object> getAuthorizedPatientHistoryForHospital(UUID patientId) {
        UUID currentHospitalId = tenantAccessService.requireCurrentHospitalId();
        Optional<PatientConsent> consentOpt = consentRepository
                .findFirstByPatientIdAndTargetHospitalIdAndStatusOrderByGrantedAtDesc(
                        patientId, currentHospitalId, "GRANTED");

        PatientConsent consent = consentOpt.orElse(null);

        List<Consultation> consultations = consultationRepository.findByPatientIdOrderByCreatedAtDesc(patientId).stream()
                .filter(c -> c.getHospitalId().equals(currentHospitalId)
                        || (consent != null && consent.isShareMedicalHistory()))
                .toList();

        List<Prescription> prescriptions = prescriptionRepository.findByPatientIdOrderByCreatedAtDesc(patientId).stream()
                .filter(p -> p.getHospitalId().equals(currentHospitalId)
                        || (consent != null && consent.isSharePrescriptions()))
                .toList();

        List<LabReport> labReports = labReportRepository.findByPatientIdAndStatusOrderByPublishedAtDesc(patientId, "PUBLISHED").stream()
                .filter(r -> r.getHospitalId().equals(currentHospitalId)
                        || (consent != null && consent.isShareLabReports()))
                .toList();

        List<ScanReport> scanReports = scanReportRepository.findByPatientIdAndStatusOrderByPublishedAtDesc(patientId, "PUBLISHED").stream()
                .filter(r -> r.getHospitalId().equals(currentHospitalId)
                        || (consent != null && consent.isShareScanReports()))
                .toList();

        List<MedicalRecord> timeline = medicalRecordRepository.findByPatientIdOrderByCreatedAtDesc(patientId).stream()
                .filter(m -> m.getHospitalId().equals(currentHospitalId)
                        || (consent != null && isRecordTypeShared(consent, m.getRecordType())))
                .toList();

        auditService.log(currentHospitalId, "PATIENT_RECORDS_ACCESSED", "PATIENT", patientId.toString(),
                "SUCCESS", "Accessed authorized records (crossHospitalConsent=" + (consent != null) + ")");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("crossHospitalConsentActive", consent != null);
        result.put("consultations", consultations);
        result.put("prescriptions", prescriptions);
        result.put("labReports", labReports);
        result.put("scanReports", scanReports);
        result.put("timeline", timeline);
        return result;
    }

    public void assertCanReadHospitalScopedOrSharedRecord(UUID recordHospitalId, UUID patientId, String category, UserPrincipal principal) {
        if (principal.hasRole("PATIENT")) {
            if (!patientId.equals(principal.getPatientId())) {
                throw new ForbiddenException("Cannot view another patient's medical record");
            }
            return;
        }
        UUID currentHospitalId = tenantAccessService.requireCurrentHospitalId();
        if (currentHospitalId.equals(recordHospitalId)) {
            return;
        }
        PatientConsent consent = consentRepository
                .findFirstByPatientIdAndTargetHospitalIdAndStatusOrderByGrantedAtDesc(
                        patientId, currentHospitalId, "GRANTED")
                .orElse(null);

        if (consent == null || !isRecordTypeShared(consent, category)) {
            auditService.log(currentHospitalId, "UNAUTHORIZED_RECORD_ACCESS", category, patientId.toString(),
                    "DENIED", "Attempted access to record from hospital " + recordHospitalId + " without consent");
            throw new ForbiddenException("Patient has not authorized cross-hospital sharing for this record");
        }
    }

    private boolean isRecordTypeShared(PatientConsent consent, String type) {
        return switch (type.toUpperCase()) {
            case "PRESCRIPTION" -> consent.isSharePrescriptions();
            case "LAB_REPORT" -> consent.isShareLabReports();
            case "SCAN_REPORT" -> consent.isShareScanReports();
            default -> consent.isShareMedicalHistory();
        };
    }
}
