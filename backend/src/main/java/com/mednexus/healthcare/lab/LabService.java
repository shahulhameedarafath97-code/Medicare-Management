package com.mednexus.healthcare.lab;

import com.mednexus.healthcare.clinical.PdfGeneratorService;
import com.mednexus.healthcare.common.*;
import com.mednexus.healthcare.hospital.DoctorRepository;
import com.mednexus.healthcare.hospital.Hospital;
import com.mednexus.healthcare.hospital.HospitalRepository;
import com.mednexus.healthcare.notification.NotificationService;
import com.mednexus.healthcare.patient.Patient;
import com.mednexus.healthcare.patient.PatientRepository;
import com.mednexus.healthcare.platform.AuditService;
import com.mednexus.healthcare.records.MedicalRecord;
import com.mednexus.healthcare.records.MedicalRecordAccessService;
import com.mednexus.healthcare.records.MedicalRecordRepository;
import com.mednexus.healthcare.security.TenantAccessService;
import com.mednexus.healthcare.security.UserPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@Service
public class LabService {

    public record LabCategoryRequest(@NotBlank String name, String description) {}

    public record LabTestRequest(
            UUID categoryId,
            @NotBlank String testCode,
            @NotBlank String name,
            @NotBlank String sampleType,
            String parametersJson,
            BigDecimal price,
            int turnaroundHours
    ) {}

    public record CreateLabOrderRequest(
            @NotNull UUID patientId,
            UUID consultationId,
            UUID tokenId,
            @NotEmpty List<UUID> labTestIds,
            String notes
    ) {}

    public record CollectSampleRequest(@NotBlank String sampleType) {}

    public record ResultEntryItem(
            @NotBlank String parameterName,
            @NotBlank String resultValue,
            String unit,
            String referenceRange,
            String flag
    ) {}

    public record SubmitLabReportRequest(
            @NotBlank String testName,
            String remarks,
            @NotEmpty List<@Valid ResultEntryItem> results
    ) {}

    public record AmendLabReportRequest(
            @NotBlank String amendmentReason,
            String remarks,
            @NotEmpty List<@Valid ResultEntryItem> results
    ) {}

    private final LabCategoryRepository categoryRepository;
    private final LabTestRepository testRepository;
    private final LabOrderRepository orderRepository;
    private final LabOrderItemRepository orderItemRepository;
    private final LabSampleRepository sampleRepository;
    private final LabReportRepository reportRepository;
    private final LabReportResultRepository resultRepository;
    private final DoctorRepository doctorRepository;
    private final HospitalRepository hospitalRepository;
    private final PatientRepository patientRepository;
    private final MedicalRecordRepository medicalRecordRepository;
    private final MedicalRecordAccessService recordAccessService;
    private final PdfGeneratorService pdfGeneratorService;
    private final NotificationService notificationService;
    private final TenantAccessService tenantAccessService;
    private final AuditService auditService;

    public LabService(
            LabCategoryRepository categoryRepository,
            LabTestRepository testRepository,
            LabOrderRepository orderRepository,
            LabOrderItemRepository orderItemRepository,
            LabSampleRepository sampleRepository,
            LabReportRepository reportRepository,
            LabReportResultRepository resultRepository,
            DoctorRepository doctorRepository,
            HospitalRepository hospitalRepository,
            PatientRepository patientRepository,
            MedicalRecordRepository medicalRecordRepository,
            MedicalRecordAccessService recordAccessService,
            PdfGeneratorService pdfGeneratorService,
            NotificationService notificationService,
            TenantAccessService tenantAccessService,
            AuditService auditService
    ) {
        this.categoryRepository = categoryRepository;
        this.testRepository = testRepository;
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.sampleRepository = sampleRepository;
        this.reportRepository = reportRepository;
        this.resultRepository = resultRepository;
        this.doctorRepository = doctorRepository;
        this.hospitalRepository = hospitalRepository;
        this.patientRepository = patientRepository;
        this.medicalRecordRepository = medicalRecordRepository;
        this.recordAccessService = recordAccessService;
        this.pdfGeneratorService = pdfGeneratorService;
        this.notificationService = notificationService;
        this.tenantAccessService = tenantAccessService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<LabCategory> listCategories() {
        return categoryRepository.findByHospitalIdOrderByNameAsc(tenantAccessService.requireCurrentHospitalId());
    }

    @Transactional
    public LabCategory createCategory(LabCategoryRequest req) {
        LabCategory cat = new LabCategory();
        cat.setHospitalId(tenantAccessService.requireCurrentHospitalId());
        cat.setName(req.name().trim());
        cat.setDescription(req.description());
        return categoryRepository.save(cat);
    }

    @Transactional(readOnly = true)
    public List<LabTest> listTests() {
        return testRepository.findByHospitalIdOrderByNameAsc(tenantAccessService.requireCurrentHospitalId());
    }

    @Transactional
    public LabTest createTest(LabTestRequest req) {
        LabTest test = new LabTest();
        test.setHospitalId(tenantAccessService.requireCurrentHospitalId());
        test.setCategoryId(req.categoryId());
        test.setTestCode(req.testCode().trim().toUpperCase());
        test.setName(req.name().trim());
        test.setSampleType(req.sampleType().trim());
        test.setParametersJson(req.parametersJson());
        test.setPrice(req.price() != null ? req.price() : BigDecimal.ZERO);
        test.setTurnaroundHours(req.turnaroundHours() > 0 ? req.turnaroundHours() : 24);
        return testRepository.save(test);
    }

    @Transactional(readOnly = true)
    public List<LabOrder> listOrders() {
        return orderRepository.findByHospitalIdOrderByCreatedAtDesc(tenantAccessService.requireCurrentHospitalId());
    }

    @Transactional
    public LabOrder createOrder(CreateLabOrderRequest req, UserPrincipal principal) {
        UUID hospitalId = tenantAccessService.requireCurrentHospitalId();
        Patient patient = patientRepository.findById(req.patientId())
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found"));

        LabOrder order = new LabOrder();
        order.setOrderCode(CodeGenerator.nextCode("LAB"));
        order.setHospitalId(hospitalId);
        order.setPatientId(patient.getId());
        doctorRepository.findByUserId(principal.getUserId()).ifPresent(d -> order.setDoctorId(d.getId()));
        order.setConsultationId(req.consultationId());
        order.setTokenId(req.tokenId());
        order.setStatus("ORDERED");
        order.setNotes(req.notes());
        final LabOrder savedOrder = orderRepository.save(order);

        for (UUID testId : req.labTestIds()) {
            LabTest test = testRepository.findById(testId)
                    .orElseThrow(() -> new ResourceNotFoundException("Lab test not found"));
            tenantAccessService.assertStrictlyHospitalStaff(test.getHospitalId());
            LabOrderItem item = new LabOrderItem();
            item.setLabOrderId(savedOrder.getId());
            item.setLabTestId(test.getId());
            item.setTestName(test.getName());
            item.setPrice(test.getPrice());
            savedOrder.getItems().add(orderItemRepository.save(item));
        }

        auditService.log(hospitalId, "LAB_ORDER_CREATED", "LAB_ORDER", savedOrder.getOrderCode(), "SUCCESS",
                "Ordered " + savedOrder.getItems().size() + " lab test(s)");
        return savedOrder;
    }

    @Transactional
    public LabSample collectSample(UUID orderId, CollectSampleRequest req, UserPrincipal principal) {
        LabOrder order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Lab order not found"));
        tenantAccessService.assertStrictlyHospitalStaff(order.getHospitalId());

        LabSample sample = new LabSample();
        sample.setHospitalId(order.getHospitalId());
        sample.setLabOrderId(order.getId());
        sample.setSampleBarcode(CodeGenerator.nextCode("SMP"));
        sample.setSampleType(req.sampleType().trim());
        sample.setStatus("COLLECTED");
        sample.setCollectedByUserId(principal.getUserId());
        sample = sampleRepository.save(sample);

        order.setStatus("SAMPLE_COLLECTED");
        orderRepository.save(order);
        return sample;
    }

    @Transactional
    public LabReport submitReportForVerification(UUID orderId, SubmitLabReportRequest req, UserPrincipal principal) {
        LabOrder order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Lab order not found"));
        tenantAccessService.assertStrictlyHospitalStaff(order.getHospitalId());

        String sampleType = sampleRepository.findByLabOrderId(orderId).stream()
                .findFirst().map(LabSample::getSampleType).orElse("Blood");
        Instant collectedAt = sampleRepository.findByLabOrderId(orderId).stream()
                .findFirst().map(LabSample::getCollectedAt).orElse(Instant.now());

        LabReport report = saveReportGraph(
                order.getHospitalId(), order.getPatientId(), order.getId(), order.getDoctorId(),
                req.testName(), sampleType, collectedAt, "PENDING_VERIFICATION",
                principal.getUserId(), null, null, null, req.remarks(), req.results()
        );

        order.setStatus("RESULT_SUBMITTED");
        orderRepository.save(order);
        return report;
    }

    @Transactional
    public LabReport verifyAndPublishReport(UUID reportId, UserPrincipal principal) {
        LabReport report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Lab report not found"));
        tenantAccessService.assertStrictlyHospitalStaff(report.getHospitalId());

        if ("PUBLISHED".equals(report.getStatus())) {
            throw new ConflictException("Lab report is already published and finalized");
        }

        report.setStatus("PUBLISHED");
        report.setVerifiedByUserId(principal.getUserId());
        report.setVerifiedAt(Instant.now());
        report.setPublishedAt(Instant.now());
        report = reportRepository.save(report);

        orderRepository.findById(report.getLabOrderId()).ifPresent(o -> {
            o.setStatus("COMPLETED");
            orderRepository.save(o);
        });

        MedicalRecord mr = new MedicalRecord();
        mr.setHospitalId(report.getHospitalId());
        mr.setPatientId(report.getPatientId());
        mr.setCreatedByUserId(principal.getUserId());
        mr.setRecordType("LAB_REPORT");
        mr.setReferenceId(report.getId());
        mr.setTitle("Lab Report " + report.getReportCode() + " — " + report.getTestName());
        mr.setSummary("Verified & published laboratory diagnostic report");
        medicalRecordRepository.save(mr);

        Patient patient = patientRepository.findById(report.getPatientId()).orElse(null);
        if (patient != null) {
            notificationService.notifyUser(report.getHospitalId(), patient.getUserId(), "LAB_REPORT_PUBLISHED",
                    "Lab Report Ready: " + report.getTestName(),
                    "Your verified lab report (" + report.getReportCode() + ") is now available.");
        }

        auditService.log(report.getHospitalId(), "LAB_REPORT_PUBLISHED", "LAB_REPORT", report.getReportCode(),
                "SUCCESS", "Verified and published");
        return report;
    }

    @Transactional
    public LabReport amendPublishedReport(UUID reportId, AmendLabReportRequest req, UserPrincipal principal) {
        LabReport original = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Lab report not found"));
        tenantAccessService.assertStrictlyHospitalStaff(original.getHospitalId());

        LabReport amended = saveReportGraph(
                original.getHospitalId(), original.getPatientId(), original.getLabOrderId(), original.getDoctorId(),
                original.getTestName(), original.getSampleType(), original.getSampleCollectionDate(),
                "PUBLISHED", original.getTechnicianUserId(), principal.getUserId(),
                original.getId(), req.amendmentReason(), req.remarks(), req.results()
        );
        amended.setVerifiedAt(Instant.now());
        amended.setPublishedAt(Instant.now());
        amended = reportRepository.save(amended);

        auditService.log(original.getHospitalId(), "LAB_REPORT_AMENDED", "LAB_REPORT", amended.getReportCode(),
                "SUCCESS", "Amended " + original.getReportCode() + ": " + req.amendmentReason());
        return amended;
    }

    @Transactional
    public void rejectDirectEdit(UUID reportId) {
        LabReport report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Lab report not found"));
        if ("PUBLISHED".equals(report.getStatus())) {
            throw new ConflictException("Published lab reports cannot be modified directly. Submit an authorized amendment.");
        }
    }

    @Transactional(readOnly = true)
    public List<LabReport> listHospitalReports() {
        return reportRepository.findByHospitalIdOrderByCreatedAtDesc(tenantAccessService.requireCurrentHospitalId());
    }

    @Transactional(readOnly = true)
    public List<LabReport> listPatientPublishedReports(UserPrincipal principal) {
        return reportRepository.findByPatientIdAndStatusOrderByPublishedAtDesc(principal.getPatientId(), "PUBLISHED");
    }

    @Transactional
    public byte[] generatePdf(UUID reportId, UserPrincipal principal) {
        LabReport report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Lab report not found"));
        if (principal.hasRole("PATIENT") && !"PUBLISHED".equals(report.getStatus())) {
            throw new ForbiddenException("Unverified lab reports are not accessible to patients");
        }
        recordAccessService.assertCanReadHospitalScopedOrSharedRecord(
                report.getHospitalId(), report.getPatientId(), "LAB_REPORT", principal);
        Hospital hospital = hospitalRepository.findById(report.getHospitalId())
                .orElseThrow(() -> new ResourceNotFoundException("Hospital not found"));
        Patient patient = patientRepository.findById(report.getPatientId())
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found"));
        return pdfGeneratorService.generateLabReportPdf(hospital, patient, report);
    }

    private LabReport saveReportGraph(
            UUID hospitalId, UUID patientId, UUID orderId, UUID doctorId,
            String testName, String sampleType, Instant sampleCollectionDate,
            String status, UUID techUserId, UUID verifiedByUserId,
            UUID amendmentOfId, String amendmentReason, String remarks, List<ResultEntryItem> items
    ) {
        LabReport report = new LabReport();
        report.setReportCode(CodeGenerator.nextCode("LBR"));
        report.setHospitalId(hospitalId);
        report.setPatientId(patientId);
        report.setLabOrderId(orderId);
        report.setDoctorId(doctorId);
        report.setTestName(testName);
        report.setSampleType(sampleType);
        report.setSampleCollectionDate(sampleCollectionDate);
        report.setStatus(status);
        report.setTechnicianUserId(techUserId);
        report.setVerifiedByUserId(verifiedByUserId);
        report.setAmendmentOfId(amendmentOfId);
        report.setAmendmentReason(amendmentReason);
        report.setRemarks(remarks);
        final LabReport saved = reportRepository.save(report);

        for (ResultEntryItem item : items) {
            LabReportResult r = new LabReportResult();
            r.setLabReportId(saved.getId());
            r.setParameterName(item.parameterName());
            r.setResultValue(item.resultValue());
            r.setUnit(item.unit());
            r.setReferenceRange(item.referenceRange());
            r.setFlag(item.flag());
            saved.getResults().add(resultRepository.save(r));
        }
        return saved;
    }
}
