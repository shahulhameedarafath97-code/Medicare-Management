package com.mednexus.healthcare.ai;

import com.mednexus.healthcare.clinical.Prescription;
import com.mednexus.healthcare.clinical.PrescriptionRepository;
import com.mednexus.healthcare.hospital.*;
import com.mednexus.healthcare.lab.LabReport;
import com.mednexus.healthcare.lab.LabReportRepository;
import com.mednexus.healthcare.patient.Patient;
import com.mednexus.healthcare.patient.PatientRepository;
import com.mednexus.healthcare.platform.SuperAdminService;
import com.mednexus.healthcare.records.MedicalRecordAccessService;
import com.mednexus.healthcare.scan.ScanReport;
import com.mednexus.healthcare.scan.ScanReportRepository;
import com.mednexus.healthcare.security.TenantAccessService;
import com.mednexus.healthcare.security.UserPrincipal;
import com.mednexus.healthcare.token.TokenRepository;
import jakarta.validation.constraints.NotBlank;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

@Service
public class AiOrchestratorService {

    private static final List<String> EMERGENCY_KEYWORDS = List.of(
            "chest pain", "can't breathe", "cannot breathe", "difficulty breathing", "shortness of breath",
            "unconscious", "fainted", "stroke", "face drooping", "slurred speech", "severe bleeding",
            "heart attack", "suicidal", "suicide", "seizure", "anaphylaxis", "choking"
    );

    public record AiQueryRequest(
            @NotBlank String prompt,
            UUID patientId,
            UUID reportId
    ) {}

    public record AiResponseDto(
            String assistantRole,
            String response,
            String providerName,
            boolean requiresDoctorApproval,
            boolean emergencyAlert,
            String disclaimer
    ) {}

    private final OpenAiCompatibleProvider openAiProvider;
    private final AiConversationRepository conversationRepository;
    private final AiUsageLogRepository usageLogRepository;
    private final SuperAdminService superAdminService;
    private final HospitalManagementService hospitalManagementService;
    private final MedicalRecordAccessService recordAccessService;
    private final PatientRepository patientRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final LabReportRepository labReportRepository;
    private final ScanReportRepository scanReportRepository;
    private final HospitalRepository hospitalRepository;
    private final DepartmentRepository departmentRepository;
    private final DoctorRepository doctorRepository;
    private final TokenRepository tokenRepository;
    private final TenantAccessService tenantAccessService;

    public AiOrchestratorService(
            OpenAiCompatibleProvider openAiProvider,
            AiConversationRepository conversationRepository,
            AiUsageLogRepository usageLogRepository,
            SuperAdminService superAdminService,
            HospitalManagementService hospitalManagementService,
            MedicalRecordAccessService recordAccessService,
            PatientRepository patientRepository,
            PrescriptionRepository prescriptionRepository,
            LabReportRepository labReportRepository,
            ScanReportRepository scanReportRepository,
            HospitalRepository hospitalRepository,
            DepartmentRepository departmentRepository,
            DoctorRepository doctorRepository,
            TokenRepository tokenRepository,
            TenantAccessService tenantAccessService
    ) {
        this.openAiProvider = openAiProvider;
        this.conversationRepository = conversationRepository;
        this.usageLogRepository = usageLogRepository;
        this.superAdminService = superAdminService;
        this.hospitalManagementService = hospitalManagementService;
        this.recordAccessService = recordAccessService;
        this.patientRepository = patientRepository;
        this.prescriptionRepository = prescriptionRepository;
        this.labReportRepository = labReportRepository;
        this.scanReportRepository = scanReportRepository;
        this.hospitalRepository = hospitalRepository;
        this.departmentRepository = departmentRepository;
        this.doctorRepository = doctorRepository;
        this.tokenRepository = tokenRepository;
        this.tenantAccessService = tenantAccessService;
    }

    @Transactional
    public AiResponseDto askSuperAdminAssistant(AiQueryRequest req, UserPrincipal principal) {
        var stats = superAdminService.getDashboardStats();
        String context = "Platform Stats -> Hospitals: %d (Active: %d, Inactive: %d, Suspended: %d), Patients: %d, Doctors: %d, Staff: %d, Appointments: %d, Tokens: %d, Lab Orders: %d, Scan Orders: %d, AI Calls: %d"
                .formatted(stats.totalHospitals(), stats.activeHospitals(), stats.inactiveHospitals(), stats.suspendedHospitals(),
                        stats.totalPatients(), stats.totalDoctors(), stats.totalHospitalStaff(),
                        stats.totalAppointments(), stats.totalTokenBookings(), stats.totalLabOrders(), stats.totalScanOrders(), stats.aiUsageCount());

        String systemPrompt = "You are the MedNexus Super Admin Platform Analytics Assistant. Summarize platform operations concisely and accurately using ONLY provided metrics. Context: " + context;
        String fallback = """
                **Platform Operations Summary**
                - Registered Hospitals: %d (%d Active, %d Inactive, %d Suspended)
                - Global Patients: %d | Doctors: %d | Staff: %d
                - Total Appointments: %d | Tokens Issued: %d
                - Diagnostics: %d Lab Orders, %d Scan Orders
                - AI Interactions Logged: %d

                **Insight for your query ("%s"):**
                All active tenants are isolated by `hospital_id`. You can onboard new hospitals, assign Hospital Admins, or review cross-platform audit logs from the Super Admin sidebar.
                """.formatted(stats.totalHospitals(), stats.activeHospitals(), stats.inactiveHospitals(), stats.suspendedHospitals(),
                stats.totalPatients(), stats.totalDoctors(), stats.totalHospitalStaff(),
                stats.totalAppointments(), stats.totalTokenBookings(), stats.totalLabOrders(), stats.totalScanOrders(),
                stats.aiUsageCount(), req.prompt());

        return executeAndLog(null, principal, "SUPER_ADMIN_AI", systemPrompt, req.prompt(), fallback, false, false,
                "Platform AI insights are for operational guidance.");
    }

    @Transactional
    public AiResponseDto askHospitalAdminAssistant(AiQueryRequest req, UserPrincipal principal) {
        UUID hospitalId = tenantAccessService.requireCurrentHospitalId();
        var stats = hospitalManagementService.getDashboardStats();
        long todayTokens = tokenRepository.countByHospitalIdAndAppointmentDate(hospitalId, LocalDate.now());
        String context = "Hospital: %s (%s). Doctors: %d, Departments: %d, Nurses: %d, Patients: %d, Today's Appointments: %d, Today's Tokens: %d, Active Queues: %d, Pending Lab Reports: %d, Pending Scan Reports: %d, Facilities: %d"
                .formatted(stats.hospital().getName(), stats.hospital().getHospitalCode(), stats.totalDoctors(), stats.totalDepartments(),
                        stats.totalNurses(), stats.totalPatients(), stats.todaysAppointments(), todayTokens,
                        stats.activeTokenQueues(), stats.pendingLabReports(), stats.pendingScanReports(), stats.hospitalFacilities().size());

        String systemPrompt = "You are the MedNexus Hospital Operations Assistant strictly scoped to hospital " + stats.hospital().getName() + ". Never fabricate cross-hospital data. Context: " + context;
        String fallback = """
                **%s — Operational Snapshot**
                - Departments: %d | Active Doctors: %d | Nurses: %d | Registered Patients: %d
                - Today's Appointments: %d | Today's Tokens: %d | Active Queue Items: %d
                - Pending Diagnostics: %d Lab Reports, %d Scan Reports
                - Configured Facilities: %d

                **Recommendation for "%s":**
                Monitor active queue throughput in Reception Queue Management and verify pending diagnostic reports with Lab/Radiology Admins.
                """.formatted(stats.hospital().getName(), stats.totalDepartments(), stats.totalDoctors(), stats.totalNurses(),
                stats.totalPatients(), stats.todaysAppointments(), todayTokens, stats.activeTokenQueues(),
                stats.pendingLabReports(), stats.pendingScanReports(), stats.hospitalFacilities().size(), req.prompt());

        return executeAndLog(hospitalId, principal, "HOSPITAL_ADMIN_AI", systemPrompt, req.prompt(), fallback, false, false,
                "Scoped strictly to your assigned hospital.");
    }

    @Transactional
    public AiResponseDto askDoctorAssistant(AiQueryRequest req, UserPrincipal principal) {
        UUID hospitalId = tenantAccessService.requireCurrentHospitalId();
        StringBuilder patientContext = new StringBuilder();
        if (req.patientId() != null) {
            Patient p = patientRepository.findById(req.patientId()).orElse(null);
            if (p != null) {
                Map<String, Object> history = recordAccessService.getAuthorizedPatientHistoryForHospital(p.getId());
                patientContext.append("Patient ").append(p.getFullName()).append(" (").append(p.getGlobalPatientId())
                        .append("), Allergies: ").append(p.getAllergies() != null ? p.getAllergies() : "None recorded")
                        .append(", Authorized Consultations: ").append(((List<?>) history.get("consultations")).size())
                        .append(", Authorized Prescriptions: ").append(((List<?>) history.get("prescriptions")).size())
                        .append(", Authorized Lab Reports: ").append(((List<?>) history.get("labReports")).size());
            }
        }

        String systemPrompt = "You are a Clinical Documentation Assistant for a licensed physician. Help draft SOAP clinical notes, format prescriptions, or summarize authorized patient history. NEVER auto-diagnose or auto-prescribe; clearly state that the physician must review and approve. Context: " + patientContext;
        String fallback = """
                **Draft Clinical Documentation Support (Requires Physician Review)**
                - Context: %s
                - Query: %s

                **Structured SOAP Note Draft:**
                - **Subjective:** Document onset, duration, severity, and pertinent negatives reported by the patient.
                - **Objective:** Review recorded vitals, physical exam findings, and verified lab/scan values.
                - **Assessment:** [Physician to confirm clinical impression based on direct examination]
                - **Plan:** [Physician to select and sign medication dosage, frequency, duration, and follow-up schedule]

                *Note: AI-generated clinical drafts must be reviewed, edited, and signed by the attending doctor before saving.*
                """.formatted(patientContext.length() > 0 ? patientContext : "General clinical assistance", req.prompt());

        return executeAndLog(hospitalId, principal, "DOCTOR_AI", systemPrompt, req.prompt(), fallback, true, false,
                "Draft only — requires attending doctor review and verification before saving or prescribing.");
    }

    @Transactional
    public AiResponseDto askPatientAssistant(AiQueryRequest req, UserPrincipal principal) {
        String lower = req.prompt().toLowerCase();
        boolean isEmergency = EMERGENCY_KEYWORDS.stream().anyMatch(lower::contains);

        if (isEmergency) {
            String emergencyMsg = """
                    **URGENT MEDICAL ALERT — SEEK IMMEDIATE EMERGENCY CARE**
                    Your message mentions symptoms that may indicate a medical emergency.
                    - Please call your local emergency number (e.g., 112 / 911) or go to the nearest hospital Emergency Department immediately.
                    - Do NOT wait for an online appointment or continue a chatbot conversation when experiencing acute or severe symptoms.
                    """;
            return saveOnly(null, principal, "PATIENT_AI", req.prompt(), emergencyMsg, "safety-triage-guard",
                    false, true, "This AI assistant cannot handle emergencies. Seek immediate in-person emergency medical care.");
        }

        Patient patient = patientRepository.findById(principal.getPatientId()).orElse(null);
        StringBuilder context = new StringBuilder();
        if (patient != null) {
            List<Prescription> rxList = prescriptionRepository.findByPatientIdOrderByCreatedAtDesc(patient.getId());
            List<LabReport> labList = labReportRepository.findByPatientIdAndStatusOrderByPublishedAtDesc(patient.getId(), "PUBLISHED");
            List<ScanReport> scanList = scanReportRepository.findByPatientIdAndStatusOrderByPublishedAtDesc(patient.getId(), "PUBLISHED");
            context.append("Patient Global ID: ").append(patient.getGlobalPatientId())
                    .append(", Known Allergies: ").append(patient.getAllergies() != null ? patient.getAllergies() : "None listed")
                    .append(", Prescriptions count: ").append(rxList.size())
                    .append(", Published Lab Reports: ").append(labList.size())
                    .append(", Published Scan Reports: ").append(scanList.size());

            if (req.reportId() != null) {
                labList.stream().filter(r -> r.getId().equals(req.reportId())).findFirst().ifPresent(r -> {
                    context.append(" | Selected Lab Report ").append(r.getTestName()).append(": ");
                    r.getResults().forEach(res -> context.append(res.getParameterName()).append("=")
                            .append(res.getResultValue()).append(" ").append(res.getUnit() != null ? res.getUnit() : "")
                            .append(" (Ref: ").append(res.getReferenceRange()).append(", Flag: ").append(res.getFlag()).append("); "));
                });
                scanList.stream().filter(s -> s.getId().equals(req.reportId())).findFirst().ifPresent(s ->
                        context.append(" | Selected Scan Report ").append(s.getReportCode())
                                .append(" Impression: ").append(s.getImpression()));
            }
        }

        List<Hospital> activeHospitals = hospitalRepository.findByStatusOrderByCreatedAtDesc("ACTIVE");
        String hospNames = activeHospitals.stream().limit(5).map(h -> h.getName() + " (" + h.getCity() + ")").reduce((a, b) -> a + ", " + b).orElse("Registered Hospitals");

        String systemPrompt = "You are the MedNexus Patient Health Assistant. Explain general health concepts, published reports, or hospital departments in plain language. NEVER claim to be a doctor, NEVER diagnose, NEVER prescribe medicines, state uncertainty clearly, and advise consulting a licensed physician. Context: " + context + " | Active Hospitals: " + hospNames;
        String fallback = """
                **Health Information & Report Guidance**
                - Your Context: %s
                - Available Hospitals: %s

                **Guidance regarding "%s":**
                - I can help explain terminology on your published lab/scan reports, clarify prescription schedules issued by your doctor, or guide you on which department (e.g., General Medicine, Cardiology, Orthopedics) to book an appointment with.
                - Because I am an AI assistant and not a licensed physician, I cannot provide a medical diagnosis or prescribe medications. Please consult a qualified doctor for personalized medical advice.
                """.formatted(context.toString(), hospNames, req.prompt());

        return executeAndLog(null, principal, "PATIENT_AI", systemPrompt, req.prompt(), fallback, false, false,
                "Informational only — I am an AI assistant, not a doctor. I cannot diagnose conditions or prescribe medicines.");
    }

    @Transactional(readOnly = true)
    public List<AiConversation> getHistory(UserPrincipal principal, String assistantRole) {
        return conversationRepository.findTop30ByUserIdAndAssistantRoleOrderByCreatedAtDesc(
                principal.getUserId(), assistantRole.toUpperCase());
    }

    private AiResponseDto executeAndLog(
            UUID hospitalId, UserPrincipal principal, String assistantRole,
            String systemPrompt, String userPrompt, String fallbackText,
            boolean requiresReview, boolean emergencyAlert, String disclaimer
    ) {
        AiProvider.AiResult result = null;
        if (openAiProvider.isAvailable()) {
            result = openAiProvider.generate(systemPrompt, userPrompt);
        }
        String finalContent = result != null ? result.content() : fallbackText;
        String providerName = result != null ? result.providerName() : "clinical-fallback";
        String modelName = result != null ? result.modelName() : "mednexus-rules-v1";
        int pTokens = result != null ? result.promptTokens() : userPrompt.length() / 4;
        int cTokens = result != null ? result.completionTokens() : finalContent.length() / 4;

        AiUsageLog usage = new AiUsageLog();
        usage.setHospitalId(hospitalId);
        usage.setUserId(principal.getUserId());
        usage.setAssistantRole(assistantRole);
        usage.setProviderName(providerName);
        usage.setModelName(modelName);
        usage.setPromptTokens(pTokens);
        usage.setCompletionTokens(cTokens);
        usageLogRepository.save(usage);

        return saveOnly(hospitalId, principal, assistantRole, userPrompt, finalContent, providerName,
                requiresReview, emergencyAlert, disclaimer);
    }

    private AiResponseDto saveOnly(
            UUID hospitalId, UserPrincipal principal, String assistantRole,
            String prompt, String response, String providerName,
            boolean requiresReview, boolean emergencyAlert, String disclaimer
    ) {
        AiConversation conv = new AiConversation();
        conv.setHospitalId(hospitalId);
        conv.setUserId(principal.getUserId());
        conv.setAssistantRole(assistantRole);
        conv.setPrompt(prompt);
        conv.setResponse(response);
        conv.setProviderName(providerName);
        conv.setRequiresReview(requiresReview);
        conversationRepository.save(conv);

        return new AiResponseDto(assistantRole, response, providerName, requiresReview, emergencyAlert, disclaimer);
    }
}
