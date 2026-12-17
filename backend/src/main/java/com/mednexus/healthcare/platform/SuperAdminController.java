package com.mednexus.healthcare.platform;

import com.mednexus.healthcare.auth.LoginAttempt;
import com.mednexus.healthcare.auth.Role;
import com.mednexus.healthcare.common.ApiResponse;
import com.mednexus.healthcare.hospital.Hospital;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/super-admin")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class SuperAdminController {

    private final SuperAdminService service;

    public SuperAdminController(SuperAdminService service) {
        this.service = service;
    }

    @GetMapping("/dashboard")
    public ApiResponse<SuperAdminService.DashboardStats> dashboard() {
        return ApiResponse.ok(service.getDashboardStats());
    }

    @GetMapping("/hospitals")
    public ApiResponse<List<Hospital>> listHospitals() {
        return ApiResponse.ok(service.listHospitals());
    }

    @GetMapping("/hospitals/{hospitalId}")
    public ApiResponse<Map<String, Object>> getHospital(@PathVariable UUID hospitalId) {
        return ApiResponse.ok(service.getHospitalProfile(hospitalId));
    }

    @PostMapping("/hospitals")
    public ApiResponse<Hospital> createHospital(@Valid @RequestBody SuperAdminService.CreateHospitalRequest request) {
        return ApiResponse.ok("Hospital created", service.createHospital(request));
    }

    @PutMapping("/hospitals/{hospitalId}")
    public ApiResponse<Hospital> updateHospital(
            @PathVariable UUID hospitalId,
            @Valid @RequestBody SuperAdminService.CreateHospitalRequest request
    ) {
        return ApiResponse.ok("Hospital updated", service.updateHospital(hospitalId, request));
    }

    @PatchMapping("/hospitals/{hospitalId}/status")
    public ApiResponse<Hospital> changeStatus(@PathVariable UUID hospitalId, @RequestParam String status) {
        return ApiResponse.ok("Hospital status updated", service.changeHospitalStatus(hospitalId, status.toUpperCase()));
    }

    @PostMapping("/hospitals/{hospitalId}/admins")
    public ApiResponse<Map<String, Object>> assignHospitalAdmin(
            @PathVariable UUID hospitalId,
            @Valid @RequestBody SuperAdminService.AssignHospitalAdminRequest request
    ) {
        return ApiResponse.ok("Hospital admin assigned", service.assignHospitalAdmin(hospitalId, request));
    }

    @GetMapping("/users")
    public ApiResponse<List<Map<String, Object>>> listUsers() {
        return ApiResponse.ok(service.listPlatformAndHospitalAdmins());
    }

    @PostMapping("/users/platform-admins")
    public ApiResponse<Map<String, Object>> createPlatformAdmin(
            @Valid @RequestBody SuperAdminService.CreatePlatformAdminRequest request
    ) {
        return ApiResponse.ok("Platform admin created", service.createPlatformAdmin(request));
    }

    @PatchMapping("/users/{userId}/status")
    public ApiResponse<Map<String, Object>> updateUserStatus(@PathVariable UUID userId, @RequestParam String status) {
        return ApiResponse.ok("Account status updated", service.updateAccountStatus(userId, status.toUpperCase()));
    }

    @PostMapping("/users/{userId}/reset-password")
    public ApiResponse<Void> resetPassword(
            @PathVariable UUID userId,
            @Valid @RequestBody SuperAdminService.ResetPasswordRequest request
    ) {
        service.resetUserPassword(userId, request.newPassword());
        return ApiResponse.ok("Password reset", null);
    }

    @GetMapping("/roles")
    public ApiResponse<List<Role>> listRoles() {
        return ApiResponse.ok(service.listRoles());
    }

    @GetMapping("/settings")
    public ApiResponse<List<PlatformSetting>> listSettings() {
        return ApiResponse.ok(service.listSettings());
    }

    @PutMapping("/settings/{key}")
    public ApiResponse<PlatformSetting> updateSetting(
            @PathVariable String key,
            @Valid @RequestBody SuperAdminService.UpdateSettingRequest request
    ) {
        return ApiResponse.ok("Setting updated", service.updateSetting(key, request.settingValue()));
    }

    @GetMapping("/audit-logs")
    public ApiResponse<List<AuditLog>> auditLogs() {
        return ApiResponse.ok(service.listAuditLogs());
    }

    @GetMapping("/login-attempts")
    public ApiResponse<List<LoginAttempt>> loginAttempts() {
        return ApiResponse.ok(service.listRecentLoginAttempts());
    }

    @GetMapping("/subscription-plans")
    public ApiResponse<List<SubscriptionPlan>> subscriptionPlans() {
        return ApiResponse.ok(service.listSubscriptionPlans());
    }
}
