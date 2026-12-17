package com.mednexus.healthcare.scan;

import com.mednexus.healthcare.common.ApiResponse;
import com.mednexus.healthcare.security.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class ScanController {

    private final ScanService scanService;

    public ScanController(ScanService scanService) {
        this.scanService = scanService;
    }

    @GetMapping("/hospital/scan/services")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','RADIOLOGY_ADMIN','RADIOLOGY_TECHNICIAN','DOCTOR','RECEPTIONIST')")
    public ApiResponse<List<ScanServiceEntity>> listServices() {
        return ApiResponse.ok(scanService.listServices());
    }

    @PostMapping("/hospital/scan/services")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','RADIOLOGY_ADMIN')")
    public ApiResponse<ScanServiceEntity> createService(@Valid @RequestBody ScanService.ScanServiceRequest req) {
        return ApiResponse.ok("Scan service created", scanService.createService(req));
    }

    @GetMapping("/hospital/scan/orders")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','RADIOLOGY_ADMIN','RADIOLOGY_TECHNICIAN','DOCTOR')")
    public ApiResponse<List<ScanOrder>> listOrders() {
        return ApiResponse.ok(scanService.listOrders());
    }

    @PostMapping("/hospital/scan/orders")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','DOCTOR','RADIOLOGY_ADMIN','RECEPTIONIST')")
    public ApiResponse<ScanOrder> createOrder(
            @Valid @RequestBody ScanService.CreateScanOrderRequest req,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok("Scan order created", scanService.createOrder(req, principal));
    }

    @PatchMapping("/hospital/scan/orders/{orderId}/status")
    @PreAuthorize("hasAnyRole('RADIOLOGY_TECHNICIAN','RADIOLOGY_ADMIN','HOSPITAL_ADMIN')")
    public ApiResponse<ScanOrder> updateOrderStatus(@PathVariable UUID orderId, @RequestParam String status) {
        return ApiResponse.ok("Scan order status updated", scanService.updateOrderStatus(orderId, status));
    }

    @PostMapping(value = "/hospital/scan/orders/{orderId}/report", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('RADIOLOGY_TECHNICIAN','RADIOLOGY_ADMIN','HOSPITAL_ADMIN')")
    public ApiResponse<ScanReport> submitReport(
            @PathVariable UUID orderId,
            @RequestParam String findings,
            @RequestParam String impression,
            @RequestParam(required = false) String dicomPacsReference,
            @RequestPart(required = false) MultipartFile imageFile,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok("Scan report submitted", scanService.submitScanReport(
                orderId,
                new ScanService.SubmitScanReportRequest(findings, impression, dicomPacsReference),
                imageFile,
                principal
        ));
    }

    @PostMapping(value = "/hospital/scan/orders/{orderId}/report-json", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyRole('RADIOLOGY_TECHNICIAN','RADIOLOGY_ADMIN','HOSPITAL_ADMIN')")
    public ApiResponse<ScanReport> submitReportJson(
            @PathVariable UUID orderId,
            @Valid @RequestBody ScanService.SubmitScanReportRequest req,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok("Scan report submitted", scanService.submitScanReport(orderId, req, null, principal));
    }

    @PostMapping("/hospital/scan/reports/{reportId}/publish")
    @PreAuthorize("hasAnyRole('RADIOLOGY_ADMIN','HOSPITAL_ADMIN','DOCTOR')")
    public ApiResponse<ScanReport> publishReport(
            @PathVariable UUID reportId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok("Scan report verified and published", scanService.verifyAndPublishReport(reportId, principal));
    }

    @GetMapping("/hospital/scan/reports")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','RADIOLOGY_ADMIN','RADIOLOGY_TECHNICIAN','DOCTOR')")
    public ApiResponse<List<ScanReport>> listHospitalReports() {
        return ApiResponse.ok(scanService.listHospitalReports());
    }

    @GetMapping("/patient/scan-reports")
    @PreAuthorize("hasRole('PATIENT')")
    public ApiResponse<List<ScanReport>> listPatientReports(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(scanService.listPatientPublishedReports(principal));
    }

    @GetMapping("/scan/reports/{reportId}/pdf")
    @PreAuthorize("hasAnyRole('PATIENT','DOCTOR','RADIOLOGY_ADMIN','RADIOLOGY_TECHNICIAN','HOSPITAL_ADMIN')")
    public ResponseEntity<byte[]> downloadPdf(
            @PathVariable UUID reportId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        byte[] pdf = scanService.generatePdf(reportId, principal);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=scan-report-" + reportId + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}
