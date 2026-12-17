package com.mednexus.healthcare.scan;

import com.mednexus.healthcare.clinical.PdfGeneratorService;
import com.mednexus.healthcare.common.*;
import com.mednexus.healthcare.hospital.DoctorRepository;
import com.mednexus.healthcare.hospital.Hospital;
import com.mednexus.healthcare.hospital.HospitalRepository;
import com.mednexus.healthcare.notification.NotificationService;
import com.mednexus.healthcare.patient.Patient;
import com.mednexus.healthcare.patient.PatientRepository;
import com.mednexus.healthcare.platform.AuditService;
import com.mednexus.healthcare.records.*;
import com.mednexus.healthcare.security.TenantAccessService;
import com.mednexus.healthcare.security.UserPrincipal;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class ScanService {

    public record ScanServiceRequest(
            @NotBlank String serviceCode,
            @NotBlank String name,
            @NotBlank String modality,
            BigDecimal price,
            String workingHours
    ) {}

    public record CreateScanOrderRequest(
            @NotNull UUID patientId,
            UUID consultationId,
            @NotNull UUID scanServiceId,
            UUID tokenId,
            String clinicalIndication
    ) {}

    public record SubmitScanReportRequest(
            @NotBlank String findings,
            @NotBlank String impression,
            String dicomPacsReference
    ) {}

    private final ScanServiceRepository serviceRepository;
    private final ScanOrderRepository orderRepository;
    private final ScanReportRepository reportRepository;
    private final DoctorRepository doctorRepository;
    private final HospitalRepository hospitalRepository;
    private final PatientRepository patientRepository;
    private final MedicalRecordRepository medicalRecordRepository;
    private final MedicalDocumentRepository medicalDocumentRepository;
    private final DocumentStorageService documentStorageService;
    private final MedicalRecordAccessService recordAccessService;
    private final PdfGeneratorService pdfGeneratorService;
    private final NotificationService notificationService;
    private final TenantAccessService tenantAccessService;
    private final AuditService auditService;

    public ScanService(
            ScanServiceRepository serviceRepository,
            ScanOrderRepository orderRepository,
            ScanReportRepository reportRepository,
            DoctorRepository doctorRepository,
            HospitalRepository hospitalRepository,
            PatientRepository patientRepository,
            MedicalRecordRepository medicalRecordRepository,
            MedicalDocumentRepository medicalDocumentRepository,
            DocumentStorageService documentStorageService,
            MedicalRecordAccessService recordAccessService,
            PdfGeneratorService pdfGeneratorService,
            NotificationService notificationService,
            TenantAccessService tenantAccessService,
            AuditService auditService
    ) {
        this.serviceRepository = serviceRepository;
        this.orderRepository = orderRepository;
        this.reportRepository = reportRepository;
        this.doctorRepository = doctorRepository;
        this.hospitalRepository = hospitalRepository;
        this.patientRepository = patientRepository;
        this.medicalRecordRepository = medicalRecordRepository;
        this.medicalDocumentRepository = medicalDocumentRepository;
        this.documentStorageService = documentStorageService;
        this.recordAccessService = recordAccessService;
        this.pdfGeneratorService = pdfGeneratorService;
        this.notificationService = notificationService;
        this.tenantAccessService = tenantAccessService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<ScanServiceEntity> listServices() {
        return serviceRepository.findByHospitalIdOrderByNameAsc(tenantAccessService.requireCurrentHospitalId());
    }

    @Transactional
    public ScanServiceEntity createService(ScanServiceRequest req) {
        ScanServiceEntity entity = new ScanServiceEntity();
        entity.setHospitalId(tenantAccessService.requireCurrentHospitalId());
        entity.setServiceCode(req.serviceCode().trim().toUpperCase());
        entity.setName(req.name().trim());
        entity.setModality(req.modality().trim().toUpperCase());
        entity.setPrice(req.price() != null ? req.price() : BigDecimal.ZERO);
        entity.setWorkingHours(req.workingHours());
        return serviceRepository.save(entity);
    }

    @Transactional(readOnly = true)
    public List<ScanOrder> listOrders() {
        return orderRepository.findByHospitalIdOrderByCreatedAtDesc(tenantAccessService.requireCurrentHospitalId());
    }

    @Transactional
    public ScanOrder createOrder(CreateScanOrderRequest req, UserPrincipal principal) {
        UUID hospitalId = tenantAccessService.requireCurrentHospitalId();
        Patient patient = patientRepository.findById(req.patientId())
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found"));
        ScanServiceEntity scanSvc = serviceRepository.findById(req.scanServiceId())
                .orElseThrow(() -> new ResourceNotFoundException("Scan service not found"));
        tenantAccessService.assertStrictlyHospitalStaff(scanSvc.getHospitalId());

        ScanOrder order = new ScanOrder();
        order.setOrderCode(CodeGenerator.nextCode("SCN"));
        order.setHospitalId(hospitalId);
        order.setPatientId(patient.getId());
        doctorRepository.findByUserId(principal.getUserId()).ifPresent(d -> order.setDoctorId(d.getId()));
        order.setConsultationId(req.consultationId());
        order.setScanServiceId(scanSvc.getId());
        order.setTokenId(req.tokenId());
        order.setClinicalIndication(req.clinicalIndication());
        order.setStatus("ORDERED");
        order.setDicomStudyUid("1.2.840.10008." + System.currentTimeMillis());
        ScanOrder savedOrder = orderRepository.save(order);

        auditService.log(hospitalId, "SCAN_ORDER_CREATED", "SCAN_ORDER", savedOrder.getOrderCode(), "SUCCESS", scanSvc.getName());
        return savedOrder;
    }

    @Transactional
    public ScanOrder updateOrderStatus(UUID orderId, String status) {
        ScanOrder order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Scan order not found"));
        tenantAccessService.assertStrictlyHospitalStaff(order.getHospitalId());
        order.setStatus(status.trim().toUpperCase());
        return orderRepository.save(order);
    }

    @Transactional
    public ScanReport submitScanReport(UUID orderId, SubmitScanReportRequest req, MultipartFile imageFile, UserPrincipal principal) {
        ScanOrder order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Scan order not found"));
        tenantAccessService.assertStrictlyHospitalStaff(order.getHospitalId());

        String storageKey = null;
        if (imageFile != null && !imageFile.isEmpty()) {
            storageKey = documentStorageService.store(order.getHospitalId(), order.getPatientId(), imageFile);
            MedicalDocument doc = new MedicalDocument();
            doc.setHospitalId(order.getHospitalId());
            doc.setPatientId(order.getPatientId());
            doc.setFileName(imageFile.getOriginalFilename() != null ? imageFile.getOriginalFilename() : "scan-image");
            doc.setContentType(imageFile.getContentType() != null ? imageFile.getContentType() : "application/octet-stream");
            doc.setFileSizeBytes(imageFile.getSize());
            doc.setStorageKey(storageKey);
            doc.setDocumentType("SCAN_IMAGE");
            doc.setUploadedByUserId(principal.getUserId());
            medicalDocumentRepository.save(doc);
        }

        ScanReport report = new ScanReport();
        report.setReportCode(CodeGenerator.nextCode("SCR"));
        report.setHospitalId(order.getHospitalId());
        report.setPatientId(order.getPatientId());
        report.setScanOrderId(order.getId());
        report.setFindings(req.findings());
        report.setImpression(req.impression());
        report.setStatus("PENDING_VERIFICATION");
        report.setTechnicianUserId(principal.getUserId());
        report.setImageStorageKey(storageKey);
        report.setDicomPacsReference(req.dicomPacsReference() != null ? req.dicomPacsReference() : order.getDicomStudyUid());
        report = reportRepository.save(report);

        order.setStatus("REPORT_SUBMITTED");
        orderRepository.save(order);
        return report;
    }

    @Transactional
    public ScanReport verifyAndPublishReport(UUID reportId, UserPrincipal principal) {
        ScanReport report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Scan report not found"));
        tenantAccessService.assertStrictlyHospitalStaff(report.getHospitalId());

        if ("PUBLISHED".equals(report.getStatus())) {
            throw new ConflictException("Scan report is already published");
        }

        report.setStatus("PUBLISHED");
        report.setVerifiedByUserId(principal.getUserId());
        report.setVerifiedAt(Instant.now());
        report.setPublishedAt(Instant.now());
        report = reportRepository.save(report);

        orderRepository.findById(report.getScanOrderId()).ifPresent(o -> {
            o.setStatus("COMPLETED");
            orderRepository.save(o);
        });

        MedicalRecord mr = new MedicalRecord();
        mr.setHospitalId(report.getHospitalId());
        mr.setPatientId(report.getPatientId());
        mr.setCreatedByUserId(principal.getUserId());
        mr.setRecordType("SCAN_REPORT");
        mr.setReferenceId(report.getId());
        mr.setTitle("Scan Report " + report.getReportCode());
        mr.setSummary(report.getImpression());
        medicalRecordRepository.save(mr);

        Patient patient = patientRepository.findById(report.getPatientId()).orElse(null);
        if (patient != null) {
            notificationService.notifyUser(report.getHospitalId(), patient.getUserId(), "SCAN_REPORT_PUBLISHED",
                    "Radiology Scan Report Ready (" + report.getReportCode() + ")",
                    "Your verified radiology report is now ready to view.");
        }

        auditService.log(report.getHospitalId(), "SCAN_REPORT_PUBLISHED", "SCAN_REPORT", report.getReportCode(),
                "SUCCESS", "Scan report verified and published");
        return report;
    }

    @Transactional(readOnly = true)
    public List<ScanReport> listHospitalReports() {
        return reportRepository.findByHospitalIdOrderByCreatedAtDesc(tenantAccessService.requireCurrentHospitalId());
    }

    @Transactional(readOnly = true)
    public List<ScanReport> listPatientPublishedReports(UserPrincipal principal) {
        return reportRepository.findByPatientIdAndStatusOrderByPublishedAtDesc(principal.getPatientId(), "PUBLISHED");
    }

    @Transactional
    public byte[] generatePdf(UUID reportId, UserPrincipal principal) {
        ScanReport report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Scan report not found"));
        if (principal.hasRole("PATIENT") && !"PUBLISHED".equals(report.getStatus())) {
            throw new ForbiddenException("Unverified scan reports are not accessible to patients");
        }
        recordAccessService.assertCanReadHospitalScopedOrSharedRecord(
                report.getHospitalId(), report.getPatientId(), "SCAN_REPORT", principal);
        Hospital hospital = hospitalRepository.findById(report.getHospitalId())
                .orElseThrow(() -> new ResourceNotFoundException("Hospital not found"));
        Patient patient = patientRepository.findById(report.getPatientId())
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found"));
        return pdfGeneratorService.generateScanReportPdf(hospital, patient, report);
    }
}
