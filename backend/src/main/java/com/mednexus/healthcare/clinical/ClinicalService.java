package com.mednexus.healthcare.clinical;

import com.mednexus.healthcare.common.*;
import com.mednexus.healthcare.hospital.*;
import com.mednexus.healthcare.notification.NotificationService;
import com.mednexus.healthcare.patient.Patient;
import com.mednexus.healthcare.patient.PatientRepository;
import com.mednexus.healthcare.platform.AuditService;
import com.mednexus.healthcare.records.MedicalRecord;
import com.mednexus.healthcare.records.MedicalRecordAccessService;
import com.mednexus.healthcare.records.MedicalRecordRepository;
import com.mednexus.healthcare.security.TenantAccessService;
import com.mednexus.healthcare.security.UserPrincipal;
import com.mednexus.healthcare.token.Token;
import com.mednexus.healthcare.token.TokenRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

@Service
public class ClinicalService {

    public record ConsultationRequest(
            @NotNull UUID patientId,
            UUID appointmentId,
            UUID tokenId,
            String symptoms,
            String diagnosis,
            String clinicalNotes,
            String vitalsJson,
            LocalDate followUpDate,
            boolean completeConsultation
    ) {}

    public record VitalsUpdateRequest(
            @NotNull UUID patientId,
            UUID tokenId,
            @NotBlank String vitalsJson,
            String nursingNotes
    ) {}

    public record PrescriptionItemRequest(
            @NotBlank String medicineName,
            @NotBlank String dosage,
            @NotBlank String frequency,
            @NotBlank String duration,
            String instructions
    ) {}

    public record CreatePrescriptionRequest(
            @NotNull UUID consultationId,
            @NotBlank String diagnosis,
            String symptoms,
            String instructions,
            LocalDate followUpDate,
            String doctorSignature,
            @NotEmpty List<@Valid PrescriptionItemRequest> items
    ) {}

    public record AmendPrescriptionRequest(
            @NotBlank String amendmentReason,
            @NotBlank String diagnosis,
            String instructions,
            LocalDate followUpDate,
            @NotEmpty List<@Valid PrescriptionItemRequest> items
    ) {}

    private final ConsultationRepository consultationRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final PrescriptionItemRepository prescriptionItemRepository;
    private final DoctorRepository doctorRepository;
    private final HospitalRepository hospitalRepository;
    private final PatientRepository patientRepository;
    private final TokenRepository tokenRepository;
    private final MedicalRecordRepository medicalRecordRepository;
    private final MedicalRecordAccessService recordAccessService;
    private final PdfGeneratorService pdfGeneratorService;
    private final NotificationService notificationService;
    private final TenantAccessService tenantAccessService;
    private final AuditService auditService;

    public ClinicalService(
            ConsultationRepository consultationRepository,
            PrescriptionRepository prescriptionRepository,
            PrescriptionItemRepository prescriptionItemRepository,
            DoctorRepository doctorRepository,
            HospitalRepository hospitalRepository,
            PatientRepository patientRepository,
            TokenRepository tokenRepository,
            MedicalRecordRepository medicalRecordRepository,
            MedicalRecordAccessService recordAccessService,
            PdfGeneratorService pdfGeneratorService,
            NotificationService notificationService,
            TenantAccessService tenantAccessService,
            AuditService auditService
    ) {
        this.consultationRepository = consultationRepository;
        this.prescriptionRepository = prescriptionRepository;
        this.prescriptionItemRepository = prescriptionItemRepository;
        this.doctorRepository = doctorRepository;
        this.hospitalRepository = hospitalRepository;
        this.patientRepository = patientRepository;
        this.tokenRepository = tokenRepository;
        this.medicalRecordRepository = medicalRecordRepository;
        this.recordAccessService = recordAccessService;
        this.pdfGeneratorService = pdfGeneratorService;
        this.notificationService = notificationService;
        this.tenantAccessService = tenantAccessService;
        this.auditService = auditService;
    }

    @Transactional
    public Consultation createOrUpdateConsultation(ConsultationRequest req, UserPrincipal principal) {
        UUID hospitalId = tenantAccessService.requireCurrentHospitalId();
        Doctor doctor = doctorRepository.findByUserId(principal.getUserId())
                .orElseGet(() -> doctorRepository.findByHospitalIdOrderByFullNameAsc(hospitalId).stream()
                        .findFirst()
                        .orElseThrow(() -> new BusinessException("No doctor profile associated with this hospital")));
        if (!doctor.getHospitalId().equals(hospitalId)) {
            throw new ForbiddenException("Doctor belongs to another hospital");
        }

        Patient patient = patientRepository.findById(req.patientId())
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found"));

        Consultation c = new Consultation();
        c.setConsultationCode(CodeGenerator.nextCode("CON"));
        c.setHospitalId(hospitalId);
        c.setPatientId(patient.getId());
        c.setDoctorId(doctor.getId());
        c.setAppointmentId(req.appointmentId());
        c.setTokenId(req.tokenId());
        c.setSymptoms(req.symptoms());
        c.setDiagnosis(req.diagnosis());
        c.setClinicalNotes(req.clinicalNotes());
        c.setVitalsJson(req.vitalsJson());
        c.setFollowUpDate(req.followUpDate());
        c.setStatus(req.completeConsultation() ? "COMPLETED" : "IN_PROGRESS");
        if (req.completeConsultation()) {
            c.setCompletedAt(Instant.now());
        }
        c = consultationRepository.save(c);

        if (req.tokenId() != null) {
            tokenRepository.findById(req.tokenId()).ifPresent(t -> {
                if (t.getHospitalId().equals(hospitalId)) {
                    t.setStatus(req.completeConsultation() ? "COMPLETED" : "IN_PROGRESS");
                    tokenRepository.save(t);
                }
            });
        }

        MedicalRecord mr = new MedicalRecord();
        mr.setHospitalId(hospitalId);
        mr.setPatientId(patient.getId());
        mr.setCreatedByUserId(principal.getUserId());
        mr.setRecordType("CONSULTATION");
        mr.setReferenceId(c.getId());
        mr.setTitle("Consultation — " + (c.getDiagnosis() != null ? c.getDiagnosis() : "Clinical Visit"));
        mr.setSummary("Dr. " + doctor.getFullName() + ": " + (c.getClinicalNotes() != null ? c.getClinicalNotes() : c.getSymptoms()));
        medicalRecordRepository.save(mr);

        auditService.log(hospitalId, "CONSULTATION_SAVED", "CONSULTATION", c.getConsultationCode(),
                "SUCCESS", "Consultation recorded for " + patient.getGlobalPatientId());
        return c;
    }

    @Transactional
    public MedicalRecord recordVitals(VitalsUpdateRequest req, UserPrincipal principal) {
        UUID hospitalId = tenantAccessService.requireCurrentHospitalId();
        Patient patient = patientRepository.findById(req.patientId())
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found"));
        MedicalRecord mr = new MedicalRecord();
        mr.setHospitalId(hospitalId);
        mr.setPatientId(patient.getId());
        mr.setCreatedByUserId(principal.getUserId());
        mr.setRecordType("VITALS");
        mr.setReferenceId(req.tokenId() != null ? req.tokenId() : UUID.randomUUID());
        mr.setTitle("Patient Vitals Recorded");
        mr.setSummary(req.vitalsJson() + (req.nursingNotes() != null ? " | Notes: " + req.nursingNotes() : ""));
        mr = medicalRecordRepository.save(mr);
        auditService.log(hospitalId, "VITALS_RECORDED", "PATIENT", patient.getGlobalPatientId(), "SUCCESS", "Vitals updated");
        return mr;
    }

    @Transactional
    public Prescription createPrescription(CreatePrescriptionRequest req, UserPrincipal principal) {
        UUID hospitalId = tenantAccessService.requireCurrentHospitalId();
        Consultation consultation = consultationRepository.findById(req.consultationId())
                .orElseThrow(() -> new ResourceNotFoundException("Consultation not found"));
        tenantAccessService.assertStrictlyHospitalStaff(consultation.getHospitalId());

        Doctor doctor = doctorRepository.findById(consultation.getDoctorId())
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));
        Patient patient = patientRepository.findById(consultation.getPatientId())
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found"));

        Prescription rx = savePrescriptionGraph(
                hospitalId, patient, doctor, consultation.getId(),
                req.diagnosis(), req.symptoms(), req.instructions(), req.followUpDate(),
                req.doctorSignature() != null ? req.doctorSignature() : "Dr. " + doctor.getFullName(),
                null, null, req.items()
        );

        notificationService.notifyUser(hospitalId, patient.getUserId(), "PRESCRIPTION_PUBLISHED",
                "New Prescription Available (" + rx.getPrescriptionCode() + ")",
                "Dr. " + doctor.getFullName() + " issued a new prescription for " + rx.getDiagnosis() + ".");

        return rx;
    }

    @Transactional
    public Prescription amendPrescription(UUID prescriptionId, AmendPrescriptionRequest req, UserPrincipal principal) {
        Prescription original = prescriptionRepository.findById(prescriptionId)
                .orElseThrow(() -> new ResourceNotFoundException("Prescription not found"));
        tenantAccessService.assertStrictlyHospitalStaff(original.getHospitalId());

        Doctor doctor = doctorRepository.findById(original.getDoctorId())
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));
        Patient patient = patientRepository.findById(original.getPatientId())
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found"));

        Prescription amended = savePrescriptionGraph(
                original.getHospitalId(), patient, doctor, original.getConsultationId(),
                req.diagnosis(), original.getSymptoms(), req.instructions(), req.followUpDate(),
                "Dr. " + doctor.getFullName() + " (Amended)",
                original.getId(), req.amendmentReason(), req.items()
        );

        auditService.log(original.getHospitalId(), "PRESCRIPTION_AMENDED", "PRESCRIPTION", amended.getPrescriptionCode(),
                "SUCCESS", "Amended " + original.getPrescriptionCode() + ": " + req.amendmentReason());
        return amended;
    }

    @Transactional
    public void rejectDirectModification(UUID prescriptionId) {
        Prescription rx = prescriptionRepository.findById(prescriptionId)
                .orElseThrow(() -> new ResourceNotFoundException("Prescription not found"));
        if (rx.isFinalized()) {
            throw new ConflictException("Finalized prescriptions are immutable. Create an authorized amendment instead.");
        }
    }

    @Transactional(readOnly = true)
    public List<Consultation> listHospitalConsultations() {
        return consultationRepository.findByHospitalIdOrderByCreatedAtDesc(tenantAccessService.requireCurrentHospitalId());
    }

    @Transactional(readOnly = true)
    public List<Prescription> listHospitalPrescriptions() {
        return prescriptionRepository.findByHospitalIdOrderByCreatedAtDesc(tenantAccessService.requireCurrentHospitalId());
    }

    @Transactional(readOnly = true)
    public List<Prescription> listPatientPrescriptions(UserPrincipal principal) {
        return prescriptionRepository.findByPatientIdOrderByCreatedAtDesc(principal.getPatientId());
    }

    @Transactional
    public byte[] generatePrescriptionPdf(UUID prescriptionId, UserPrincipal principal) {
        Prescription rx = prescriptionRepository.findById(prescriptionId)
                .orElseThrow(() -> new ResourceNotFoundException("Prescription not found"));
        recordAccessService.assertCanReadHospitalScopedOrSharedRecord(
                rx.getHospitalId(), rx.getPatientId(), "PRESCRIPTION", principal);

        Hospital hospital = hospitalRepository.findById(rx.getHospitalId())
                .orElseThrow(() -> new ResourceNotFoundException("Hospital not found"));
        Patient patient = patientRepository.findById(rx.getPatientId())
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found"));
        Doctor doctor = doctorRepository.findById(rx.getDoctorId())
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));

        return pdfGeneratorService.generatePrescriptionPdf(hospital, patient, doctor, rx);
    }

    private Prescription savePrescriptionGraph(
            UUID hospitalId, Patient patient, Doctor doctor, UUID consultationId,
            String diagnosis, String symptoms, String instructions, LocalDate followUpDate,
            String signature, UUID amendmentOfId, String amendmentReason, List<PrescriptionItemRequest> items
    ) {
        Prescription rx = new Prescription();
        rx.setPrescriptionCode(CodeGenerator.nextCode("RX"));
        rx.setHospitalId(hospitalId);
        rx.setPatientId(patient.getId());
        rx.setDoctorId(doctor.getId());
        rx.setConsultationId(consultationId);
        rx.setDiagnosis(diagnosis);
        rx.setSymptoms(symptoms);
        rx.setInstructions(instructions);
        rx.setFollowUpDate(followUpDate);
        rx.setDoctorSignature(signature);
        rx.setFinalized(true);
        rx.setAmendmentOfId(amendmentOfId);
        rx.setAmendmentReason(amendmentReason);
        rx.setPrescribedDate(LocalDate.now());
        rx = prescriptionRepository.save(rx);

        List<PrescriptionItem> savedItems = new ArrayList<>();
        for (PrescriptionItemRequest itemReq : items) {
            PrescriptionItem item = new PrescriptionItem();
            item.setPrescriptionId(rx.getId());
            item.setMedicineName(itemReq.medicineName());
            item.setDosage(itemReq.dosage());
            item.setFrequency(itemReq.frequency());
            item.setDuration(itemReq.duration());
            item.setInstructions(itemReq.instructions());
            savedItems.add(prescriptionItemRepository.save(item));
        }
        rx.getItems().addAll(savedItems);

        MedicalRecord mr = new MedicalRecord();
        mr.setHospitalId(hospitalId);
        mr.setPatientId(patient.getId());
        mr.setCreatedByUserId(doctor.getUserId());
        mr.setRecordType("PRESCRIPTION");
        mr.setReferenceId(rx.getId());
        mr.setTitle("Prescription " + rx.getPrescriptionCode() + " — " + diagnosis);
        mr.setSummary(savedItems.size() + " medicine(s) prescribed by Dr. " + doctor.getFullName());
        medicalRecordRepository.save(mr);

        return rx;
    }
}
