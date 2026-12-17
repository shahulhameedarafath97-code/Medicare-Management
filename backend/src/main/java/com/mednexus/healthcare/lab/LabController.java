package com.mednexus.healthcare.lab;

import com.mednexus.healthcare.common.ApiResponse;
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
public class LabController {

    private final LabService labService;

    public LabController(LabService labService) {
        this.labService = labService;
    }

    @GetMapping("/hospital/lab/categories")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','LAB_ADMIN','LAB_TECHNICIAN','DOCTOR')")
    public ApiResponse<List<LabCategory>> listCategories() {
        return ApiResponse.ok(labService.listCategories());
    }

    @PostMapping("/hospital/lab/categories")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','LAB_ADMIN')")
    public ApiResponse<LabCategory> createCategory(@Valid @RequestBody LabService.LabCategoryRequest req) {
        return ApiResponse.ok("Category created", labService.createCategory(req));
    }

    @GetMapping("/hospital/lab/tests")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','LAB_ADMIN','LAB_TECHNICIAN','DOCTOR','RECEPTIONIST')")
    public ApiResponse<List<LabTest>> listTests() {
        return ApiResponse.ok(labService.listTests());
    }

    @PostMapping("/hospital/lab/tests")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','LAB_ADMIN')")
    public ApiResponse<LabTest> createTest(@Valid @RequestBody LabService.LabTestRequest req) {
        return ApiResponse.ok("Lab test created", labService.createTest(req));
    }

    @GetMapping("/hospital/lab/orders")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','LAB_ADMIN','LAB_TECHNICIAN','DOCTOR')")
    public ApiResponse<List<LabOrder>> listOrders() {
        return ApiResponse.ok(labService.listOrders());
    }

    @PostMapping("/hospital/lab/orders")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','DOCTOR','LAB_ADMIN','RECEPTIONIST')")
    public ApiResponse<LabOrder> createOrder(
            @Valid @RequestBody LabService.CreateLabOrderRequest req,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok("Lab order created", labService.createOrder(req, principal));
    }

    @PostMapping("/hospital/lab/orders/{orderId}/collect-sample")
    @PreAuthorize("hasAnyRole('LAB_TECHNICIAN','LAB_ADMIN','HOSPITAL_ADMIN')")
    public ApiResponse<LabSample> collectSample(
            @PathVariable UUID orderId,
            @Valid @RequestBody LabService.CollectSampleRequest req,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok("Sample collected", labService.collectSample(orderId, req, principal));
    }

    @PostMapping("/hospital/lab/orders/{orderId}/report")
    @PreAuthorize("hasAnyRole('LAB_TECHNICIAN','LAB_ADMIN','HOSPITAL_ADMIN')")
    public ApiResponse<LabReport> submitReport(
            @PathVariable UUID orderId,
            @Valid @RequestBody LabService.SubmitLabReportRequest req,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok("Lab report submitted for verification", labService.submitReportForVerification(orderId, req, principal));
    }

    @PostMapping("/hospital/lab/reports/{reportId}/publish")
    @PreAuthorize("hasAnyRole('LAB_ADMIN','HOSPITAL_ADMIN','DOCTOR')")
    public ApiResponse<LabReport> publishReport(
            @PathVariable UUID reportId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok("Lab report verified and published", labService.verifyAndPublishReport(reportId, principal));
    }

    @PutMapping("/hospital/lab/reports/{reportId}")
    @PreAuthorize("hasAnyRole('LAB_TECHNICIAN','LAB_ADMIN','HOSPITAL_ADMIN')")
    public ApiResponse<Void> attemptDirectEdit(@PathVariable UUID reportId) {
        labService.rejectDirectEdit(reportId);
        return ApiResponse.ok("Checked", null);
    }

    @PostMapping("/hospital/lab/reports/{reportId}/amend")
    @PreAuthorize("hasAnyRole('LAB_ADMIN','HOSPITAL_ADMIN')")
    public ApiResponse<LabReport> amendReport(
            @PathVariable UUID reportId,
            @Valid @RequestBody LabService.AmendLabReportRequest req,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok("Lab report amended", labService.amendPublishedReport(reportId, req, principal));
    }

    @GetMapping("/hospital/lab/reports")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','LAB_ADMIN','LAB_TECHNICIAN','DOCTOR')")
    public ApiResponse<List<LabReport>> listHospitalReports() {
        return ApiResponse.ok(labService.listHospitalReports());
    }

    @GetMapping("/patient/lab-reports")
    @PreAuthorize("hasRole('PATIENT')")
    public ApiResponse<List<LabReport>> listPatientReports(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(labService.listPatientPublishedReports(principal));
    }

    @GetMapping("/lab/reports/{reportId}/pdf")
    @PreAuthorize("hasAnyRole('PATIENT','DOCTOR','LAB_ADMIN','LAB_TECHNICIAN','HOSPITAL_ADMIN')")
    public ResponseEntity<byte[]> downloadPdf(
            @PathVariable UUID reportId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        byte[] pdf = labService.generatePdf(reportId, principal);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=lab-report-" + reportId + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}
