package com.mednexus.healthcare.hospital;

import com.mednexus.healthcare.common.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/hospital")
public class HospitalManagementController {

    private final HospitalManagementService service;

    public HospitalManagementController(HospitalManagementService service) {
        this.service = service;
    }

    @GetMapping("/dashboard")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','DOCTOR','NURSE','RECEPTIONIST','LAB_ADMIN','LAB_TECHNICIAN','RADIOLOGY_ADMIN','RADIOLOGY_TECHNICIAN','PHARMACIST')")
    public ApiResponse<HospitalManagementService.HospitalDashboardStats> dashboard() {
        return ApiResponse.ok(service.getDashboardStats());
    }

    @GetMapping("/profile")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','DOCTOR','NURSE','RECEPTIONIST','LAB_ADMIN','LAB_TECHNICIAN','RADIOLOGY_ADMIN','RADIOLOGY_TECHNICIAN','PHARMACIST')")
    public ApiResponse<Hospital> getProfile() {
        return ApiResponse.ok(service.getProfile());
    }

    @PutMapping("/profile")
    @PreAuthorize("hasRole('HOSPITAL_ADMIN')")
    public ApiResponse<Hospital> updateProfile(@Valid @RequestBody HospitalManagementService.HospitalProfileUpdateRequest req) {
        return ApiResponse.ok("Hospital profile updated", service.updateProfile(req));
    }

    @GetMapping("/departments")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','DOCTOR','NURSE','RECEPTIONIST','LAB_ADMIN','RADIOLOGY_ADMIN')")
    public ApiResponse<List<Department>> listDepartments() {
        return ApiResponse.ok(service.listDepartments());
    }

    @PostMapping("/departments")
    @PreAuthorize("hasRole('HOSPITAL_ADMIN')")
    public ApiResponse<Department> createDepartment(@Valid @RequestBody HospitalManagementService.DepartmentRequest req) {
        return ApiResponse.ok("Department created", service.createDepartment(req));
    }

    @PutMapping("/departments/{id}")
    @PreAuthorize("hasRole('HOSPITAL_ADMIN')")
    public ApiResponse<Department> updateDepartment(@PathVariable UUID id, @Valid @RequestBody HospitalManagementService.DepartmentRequest req) {
        return ApiResponse.ok("Department updated", service.updateDepartment(id, req));
    }

    @PatchMapping("/departments/{id}/active")
    @PreAuthorize("hasRole('HOSPITAL_ADMIN')")
    public ApiResponse<Department> toggleDepartment(@PathVariable UUID id, @RequestParam boolean active) {
        return ApiResponse.ok("Department updated", service.setDepartmentActive(id, active));
    }

    @GetMapping("/doctors")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','DOCTOR','NURSE','RECEPTIONIST')")
    public ApiResponse<List<Doctor>> listDoctors() {
        return ApiResponse.ok(service.listDoctors());
    }

    @PostMapping("/doctors")
    @PreAuthorize("hasRole('HOSPITAL_ADMIN')")
    public ApiResponse<Doctor> createDoctor(@Valid @RequestBody HospitalManagementService.DoctorRequest req) {
        return ApiResponse.ok("Doctor created", service.createDoctor(req));
    }

    @PutMapping("/doctors/{id}")
    @PreAuthorize("hasRole('HOSPITAL_ADMIN')")
    public ApiResponse<Doctor> updateDoctor(@PathVariable UUID id, @Valid @RequestBody HospitalManagementService.DoctorRequest req) {
        return ApiResponse.ok("Doctor updated", service.updateDoctor(id, req));
    }

    @PatchMapping("/doctors/{id}/active")
    @PreAuthorize("hasRole('HOSPITAL_ADMIN')")
    public ApiResponse<Doctor> toggleDoctor(@PathVariable UUID id, @RequestParam boolean active) {
        return ApiResponse.ok("Doctor status updated", service.setDoctorActive(id, active));
    }

    @GetMapping("/nurses")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','NURSE','DOCTOR')")
    public ApiResponse<List<Nurse>> listNurses() {
        return ApiResponse.ok(service.listNurses());
    }

    @PostMapping("/nurses")
    @PreAuthorize("hasRole('HOSPITAL_ADMIN')")
    public ApiResponse<Nurse> createNurse(@Valid @RequestBody HospitalManagementService.NurseRequest req) {
        return ApiResponse.ok("Nurse created", service.createNurse(req));
    }

    @PutMapping("/nurses/{id}")
    @PreAuthorize("hasRole('HOSPITAL_ADMIN')")
    public ApiResponse<Nurse> updateNurse(@PathVariable UUID id, @Valid @RequestBody HospitalManagementService.NurseRequest req) {
        return ApiResponse.ok("Nurse updated", service.updateNurse(id, req));
    }

    @PatchMapping("/nurses/{id}/active")
    @PreAuthorize("hasRole('HOSPITAL_ADMIN')")
    public ApiResponse<Nurse> toggleNurse(@PathVariable UUID id, @RequestParam boolean active) {
        return ApiResponse.ok("Nurse status updated", service.setNurseActive(id, active));
    }

    @GetMapping("/staff")
    @PreAuthorize("hasRole('HOSPITAL_ADMIN')")
    public ApiResponse<List<Map<String, Object>>> listStaff() {
        return ApiResponse.ok(service.listStaff());
    }

    @PostMapping("/staff")
    @PreAuthorize("hasRole('HOSPITAL_ADMIN')")
    public ApiResponse<HospitalStaff> createStaff(@Valid @RequestBody HospitalManagementService.StaffRequest req) {
        return ApiResponse.ok("Staff created", service.createStaff(req));
    }

    @PutMapping("/staff/{id}")
    @PreAuthorize("hasRole('HOSPITAL_ADMIN')")
    public ApiResponse<HospitalStaff> updateStaff(@PathVariable UUID id, @Valid @RequestBody HospitalManagementService.StaffRequest req) {
        return ApiResponse.ok("Staff permissions updated", service.updateStaffPermissions(id, req));
    }

    @PatchMapping("/staff/{id}/active")
    @PreAuthorize("hasRole('HOSPITAL_ADMIN')")
    public ApiResponse<HospitalStaff> toggleStaff(@PathVariable UUID id, @RequestParam boolean active) {
        return ApiResponse.ok("Staff status updated", service.setStaffActive(id, active));
    }

    @GetMapping("/facilities")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','DOCTOR','NURSE','RECEPTIONIST','LAB_ADMIN','RADIOLOGY_ADMIN')")
    public ApiResponse<List<HospitalFacility>> listFacilities() {
        return ApiResponse.ok(service.listFacilities());
    }

    @PostMapping("/facilities")
    @PreAuthorize("hasRole('HOSPITAL_ADMIN')")
    public ApiResponse<HospitalFacility> createFacility(@Valid @RequestBody HospitalManagementService.FacilityRequest req) {
        return ApiResponse.ok("Facility created", service.createFacility(req));
    }

    @PutMapping("/facilities/{id}")
    @PreAuthorize("hasRole('HOSPITAL_ADMIN')")
    public ApiResponse<HospitalFacility> updateFacility(@PathVariable UUID id, @Valid @RequestBody HospitalManagementService.FacilityRequest req) {
        return ApiResponse.ok("Facility updated", service.updateFacility(id, req));
    }

    @PatchMapping("/facilities/{id}/active")
    @PreAuthorize("hasRole('HOSPITAL_ADMIN')")
    public ApiResponse<HospitalFacility> toggleFacility(@PathVariable UUID id, @RequestParam boolean active) {
        return ApiResponse.ok("Facility updated", service.setFacilityActive(id, active));
    }
}
