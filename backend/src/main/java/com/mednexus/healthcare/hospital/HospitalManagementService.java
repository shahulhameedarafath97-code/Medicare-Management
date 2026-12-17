package com.mednexus.healthcare.hospital;

import com.mednexus.healthcare.auth.*;
import com.mednexus.healthcare.common.*;
import com.mednexus.healthcare.lab.LabReportRepository;
import com.mednexus.healthcare.patient.HospitalPatientRepository;
import com.mednexus.healthcare.platform.AuditLog;
import com.mednexus.healthcare.platform.AuditLogRepository;
import com.mednexus.healthcare.platform.AuditService;
import com.mednexus.healthcare.scan.ScanReportRepository;
import com.mednexus.healthcare.security.TenantAccessService;
import com.mednexus.healthcare.token.AppointmentRepository;
import com.mednexus.healthcare.token.TokenRepository;
import jakarta.validation.constraints.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

@Service
public class HospitalManagementService {

    public record HospitalProfileUpdateRequest(
            @NotBlank String name,
            String logoUrl,
            @NotBlank String address,
            @NotBlank String phone,
            @NotBlank @Email String email,
            String openingHours,
            String emergencyContact,
            String description
    ) {}

    public record DepartmentRequest(
            @NotBlank String code,
            @NotBlank String name,
            String description,
            String scheduleSummary
    ) {}

    public record DoctorRequest(
            @NotBlank String fullName,
            @NotBlank @Email String email,
            String phone,
            String password,
            UUID departmentId,
            String profilePhotoUrl,
            @NotBlank String qualification,
            @NotBlank String specialization,
            int experienceYears,
            String consultationType,
            String availableDays,
            String workingHours,
            int appointmentDurationMinutes,
            int dailyTokenLimit,
            BigDecimal consultationFee,
            String engagementType
    ) {}

    public record NurseRequest(
            @NotBlank String fullName,
            @NotBlank @Email String email,
            String phone,
            String password,
            UUID departmentId,
            String dutySchedule,
            String permissionsJson
    ) {}

    public record StaffRequest(
            @NotBlank String fullName,
            @NotBlank @Email String email,
            String phone,
            String password,
            @NotBlank String roleCode,
            UUID departmentId,
            String staffType,
            String enabledModules,
            String customPermissions,
            boolean restrictPatientRecords
    ) {}

    public record FacilityRequest(
            @NotBlank String code,
            @NotBlank String name,
            @NotBlank String facilityType,
            String description,
            String scheduleSummary,
            LocalTime bookingStartTime,
            LocalTime bookingEndTime,
            int dailyTokenLimit,
            boolean walkInAllowed,
            boolean onlineBookingAllowed,
            BigDecimal fee
    ) {}

    public record HospitalDashboardStats(
            Hospital hospital,
            long totalDoctors,
            long totalDepartments,
            long totalNurses,
            long totalPatients,
            long todaysAppointments,
            long todaysTokenBookings,
            long activeTokenQueues,
            long pendingLabReports,
            long pendingScanReports,
            List<Doctor> availableDoctors,
            List<HospitalFacility> hospitalFacilities,
            List<AuditLog> dailyActivity
    ) {}

    private final HospitalRepository hospitalRepository;
    private final DepartmentRepository departmentRepository;
    private final DoctorRepository doctorRepository;
    private final NurseRepository nurseRepository;
    private final HospitalStaffRepository staffRepository;
    private final HospitalFacilityRepository facilityRepository;
    private final HospitalPatientRepository hospitalPatientRepository;
    private final AppointmentRepository appointmentRepository;
    private final TokenRepository tokenRepository;
    private final LabReportRepository labReportRepository;
    private final ScanReportRepository scanReportRepository;
    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final TenantAccessService tenantAccessService;
    private final AuditService auditService;

    public HospitalManagementService(
            HospitalRepository hospitalRepository,
            DepartmentRepository departmentRepository,
            DoctorRepository doctorRepository,
            NurseRepository nurseRepository,
            HospitalStaffRepository staffRepository,
            HospitalFacilityRepository facilityRepository,
            HospitalPatientRepository hospitalPatientRepository,
            AppointmentRepository appointmentRepository,
            TokenRepository tokenRepository,
            LabReportRepository labReportRepository,
            ScanReportRepository scanReportRepository,
            AuditLogRepository auditLogRepository,
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder,
            TenantAccessService tenantAccessService,
            AuditService auditService
    ) {
        this.hospitalRepository = hospitalRepository;
        this.departmentRepository = departmentRepository;
        this.doctorRepository = doctorRepository;
        this.nurseRepository = nurseRepository;
        this.staffRepository = staffRepository;
        this.facilityRepository = facilityRepository;
        this.hospitalPatientRepository = hospitalPatientRepository;
        this.appointmentRepository = appointmentRepository;
        this.tokenRepository = tokenRepository;
        this.labReportRepository = labReportRepository;
        this.scanReportRepository = scanReportRepository;
        this.auditLogRepository = auditLogRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.tenantAccessService = tenantAccessService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public HospitalDashboardStats getDashboardStats() {
        UUID hospitalId = tenantAccessService.requireCurrentHospitalId();
        Hospital hospital = hospitalRepository.findById(hospitalId)
                .orElseThrow(() -> new ResourceNotFoundException("Hospital not found"));
        LocalDate today = LocalDate.now();
        List<Doctor> activeDoctors = doctorRepository.findByHospitalIdAndActiveTrueOrderByFullNameAsc(hospitalId);
        List<HospitalFacility> facilities = facilityRepository.findByHospitalIdOrderByNameAsc(hospitalId);

        return new HospitalDashboardStats(
                hospital,
                doctorRepository.countByHospitalId(hospitalId),
                departmentRepository.countByHospitalId(hospitalId),
                nurseRepository.countByHospitalId(hospitalId),
                hospitalPatientRepository.countByHospitalId(hospitalId),
                appointmentRepository.countByHospitalIdAndAppointmentDate(hospitalId, today),
                tokenRepository.countByHospitalIdAndAppointmentDate(hospitalId, today),
                tokenRepository.countByHospitalIdAndAppointmentDateAndStatusIn(
                        hospitalId, today, List.of("BOOKED", "CONFIRMED", "CHECKED_IN", "WAITING", "IN_PROGRESS")),
                labReportRepository.countByHospitalIdAndStatusNot(hospitalId, "PUBLISHED"),
                scanReportRepository.countByHospitalIdAndStatusNot(hospitalId, "PUBLISHED"),
                activeDoctors,
                facilities,
                auditLogRepository.findTop100ByHospitalIdOrderByCreatedAtDesc(hospitalId).stream().limit(15).toList()
        );
    }

    @Transactional(readOnly = true)
    public Hospital getProfile() {
        UUID hospitalId = tenantAccessService.requireCurrentHospitalId();
        return hospitalRepository.findById(hospitalId)
                .orElseThrow(() -> new ResourceNotFoundException("Hospital not found"));
    }

    @Transactional
    public Hospital updateProfile(HospitalProfileUpdateRequest req) {
        UUID hospitalId = tenantAccessService.requireCurrentHospitalId();
        Hospital h = hospitalRepository.findById(hospitalId)
                .orElseThrow(() -> new ResourceNotFoundException("Hospital not found"));
        h.setName(req.name().trim());
        h.setLogoUrl(req.logoUrl());
        h.setAddress(req.address().trim());
        h.setPhone(req.phone().trim());
        h.setEmail(req.email().trim().toLowerCase());
        h.setOpeningHours(req.openingHours());
        h.setEmergencyContact(req.emergencyContact());
        h.setDescription(req.description());
        h = hospitalRepository.save(h);
        auditService.log(hospitalId, "HOSPITAL_PROFILE_UPDATED", "HOSPITAL", hospitalId.toString(), "SUCCESS", "Updated profile");
        return h;
    }

    // Departments
    @Transactional(readOnly = true)
    public List<Department> listDepartments() {
        return departmentRepository.findByHospitalIdOrderByNameAsc(tenantAccessService.requireCurrentHospitalId());
    }

    @Transactional
    public Department createDepartment(DepartmentRequest req) {
        UUID hospitalId = tenantAccessService.requireCurrentHospitalId();
        Department d = new Department();
        d.setHospitalId(hospitalId);
        d.setCode(req.code().trim().toUpperCase());
        d.setName(req.name().trim());
        d.setDescription(req.description());
        d.setScheduleSummary(req.scheduleSummary());
        d.setActive(true);
        d = departmentRepository.save(d);
        auditService.log(hospitalId, "DEPARTMENT_CREATED", "DEPARTMENT", d.getId().toString(), "SUCCESS", d.getName());
        return d;
    }

    @Transactional
    public Department updateDepartment(UUID deptId, DepartmentRequest req) {
        Department d = departmentRepository.findById(deptId)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found"));
        tenantAccessService.assertStrictlyHospitalStaff(d.getHospitalId());
        d.setCode(req.code().trim().toUpperCase());
        d.setName(req.name().trim());
        d.setDescription(req.description());
        d.setScheduleSummary(req.scheduleSummary());
        return departmentRepository.save(d);
    }

    @Transactional
    public Department setDepartmentActive(UUID deptId, boolean active) {
        Department d = departmentRepository.findById(deptId)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found"));
        tenantAccessService.assertStrictlyHospitalStaff(d.getHospitalId());
        d.setActive(active);
        return departmentRepository.save(d);
    }

    // Doctors
    @Transactional(readOnly = true)
    public List<Doctor> listDoctors() {
        return doctorRepository.findByHospitalIdOrderByFullNameAsc(tenantAccessService.requireCurrentHospitalId());
    }

    @Transactional
    public Doctor createDoctor(DoctorRequest req) {
        UUID hospitalId = tenantAccessService.requireCurrentHospitalId();
        if (req.password() == null || req.password().length() < 8) {
            throw new BusinessException("Password of at least 8 characters is required for new doctor");
        }
        User user = createTenantUser(hospitalId, req.email(), req.fullName(), req.phone(), req.password(), "DOCTOR");
        Doctor doc = new Doctor();
        doc.setHospitalId(hospitalId);
        doc.setUserId(user.getId());
        doc.setDepartmentId(req.departmentId());
        doc.setDoctorCode(CodeGenerator.nextCode("DOC"));
        applyDoctorFields(doc, req);
        doc.setActive(true);
        doc = doctorRepository.save(doc);
        auditService.log(hospitalId, "DOCTOR_CREATED", "DOCTOR", doc.getId().toString(), "SUCCESS", doc.getFullName());
        return doc;
    }

    @Transactional
    public Doctor updateDoctor(UUID doctorId, DoctorRequest req) {
        Doctor doc = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));
        tenantAccessService.assertStrictlyHospitalStaff(doc.getHospitalId());
        doc.setDepartmentId(req.departmentId());
        applyDoctorFields(doc, req);
        return doctorRepository.save(doc);
    }

    @Transactional
    public Doctor setDoctorActive(UUID doctorId, boolean active) {
        Doctor doc = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));
        tenantAccessService.assertStrictlyHospitalStaff(doc.getHospitalId());
        doc.setActive(active);
        userRepository.findById(doc.getUserId()).ifPresent(u -> {
            u.setStatus(active ? "ACTIVE" : "INACTIVE");
            userRepository.save(u);
        });
        return doctorRepository.save(doc);
    }

    // Nurses
    @Transactional(readOnly = true)
    public List<Nurse> listNurses() {
        return nurseRepository.findByHospitalIdOrderByFullNameAsc(tenantAccessService.requireCurrentHospitalId());
    }

    @Transactional
    public Nurse createNurse(NurseRequest req) {
        UUID hospitalId = tenantAccessService.requireCurrentHospitalId();
        if (req.password() == null || req.password().length() < 8) {
            throw new BusinessException("Password of at least 8 characters is required for new nurse");
        }
        User user = createTenantUser(hospitalId, req.email(), req.fullName(), req.phone(), req.password(), "NURSE");
        Nurse nurse = new Nurse();
        nurse.setHospitalId(hospitalId);
        nurse.setUserId(user.getId());
        nurse.setDepartmentId(req.departmentId());
        nurse.setNurseCode(CodeGenerator.nextCode("NUR"));
        nurse.setFullName(req.fullName().trim());
        nurse.setDutySchedule(req.dutySchedule());
        nurse.setPermissionsJson(req.permissionsJson());
        nurse.setActive(true);
        nurse = nurseRepository.save(nurse);
        auditService.log(hospitalId, "NURSE_CREATED", "NURSE", nurse.getId().toString(), "SUCCESS", nurse.getFullName());
        return nurse;
    }

    @Transactional
    public Nurse updateNurse(UUID nurseId, NurseRequest req) {
        Nurse nurse = nurseRepository.findById(nurseId)
                .orElseThrow(() -> new ResourceNotFoundException("Nurse not found"));
        tenantAccessService.assertStrictlyHospitalStaff(nurse.getHospitalId());
        nurse.setDepartmentId(req.departmentId());
        nurse.setFullName(req.fullName().trim());
        nurse.setDutySchedule(req.dutySchedule());
        nurse.setPermissionsJson(req.permissionsJson());
        return nurseRepository.save(nurse);
    }

    @Transactional
    public Nurse setNurseActive(UUID nurseId, boolean active) {
        Nurse nurse = nurseRepository.findById(nurseId)
                .orElseThrow(() -> new ResourceNotFoundException("Nurse not found"));
        tenantAccessService.assertStrictlyHospitalStaff(nurse.getHospitalId());
        nurse.setActive(active);
        userRepository.findById(nurse.getUserId()).ifPresent(u -> {
            u.setStatus(active ? "ACTIVE" : "INACTIVE");
            userRepository.save(u);
        });
        return nurseRepository.save(nurse);
    }

    // Staff (Reception, Lab, Scan Centre, Pharmacy, Hospital Managers)
    @Transactional(readOnly = true)
    public List<Map<String, Object>> listStaff() {
        UUID hospitalId = tenantAccessService.requireCurrentHospitalId();
        List<HospitalStaff> staffList = staffRepository.findByHospitalIdOrderByCreatedAtDesc(hospitalId);
        List<Map<String, Object>> result = new ArrayList<>();
        for (HospitalStaff s : staffList) {
            User u = userRepository.findById(s.getUserId()).orElse(null);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", s.getId());
            item.put("staffCode", s.getStaffCode());
            item.put("staffType", s.getStaffType());
            item.put("departmentId", s.getDepartmentId());
            item.put("enabledModules", s.getEnabledModules());
            item.put("customPermissions", s.getCustomPermissions());
            item.put("restrictPatientRecords", s.isRestrictPatientRecords());
            item.put("active", s.isActive());
            if (u != null) {
                item.put("userId", u.getId());
                item.put("fullName", u.getFullName());
                item.put("email", u.getEmail());
                item.put("phone", u.getPhone());
                item.put("roles", u.getRoles().stream().map(Role::getCode).toList());
            }
            result.add(item);
        }
        return result;
    }

    @Transactional
    public HospitalStaff createStaff(StaffRequest req) {
        UUID hospitalId = tenantAccessService.requireCurrentHospitalId();
        String roleCode = req.roleCode().trim().toUpperCase();
        if ("SUPER_ADMIN".equals(roleCode) || "PATIENT".equals(roleCode)) {
            throw new ForbiddenException("Hospital Admin is not permitted to assign " + roleCode + " role");
        }
        if (req.password() == null || req.password().length() < 8) {
            throw new BusinessException("Password of at least 8 characters is required");
        }
        User user = createTenantUser(hospitalId, req.email(), req.fullName(), req.phone(), req.password(), roleCode);
        HospitalStaff staff = new HospitalStaff();
        staff.setHospitalId(hospitalId);
        staff.setUserId(user.getId());
        staff.setDepartmentId(req.departmentId());
        staff.setStaffCode(CodeGenerator.nextCode("STF"));
        staff.setStaffType(req.staffType() != null && !req.staffType().isBlank() ? req.staffType() : roleCode);
        staff.setEnabledModules(req.enabledModules());
        staff.setCustomPermissions(req.customPermissions());
        staff.setRestrictPatientRecords(req.restrictPatientRecords());
        staff.setActive(true);
        staff = staffRepository.save(staff);
        auditService.log(hospitalId, "STAFF_CREATED", "STAFF", staff.getId().toString(), "SUCCESS",
                req.fullName() + " (" + roleCode + ")");
        return staff;
    }

    @Transactional
    public HospitalStaff updateStaffPermissions(UUID staffId, StaffRequest req) {
        HospitalStaff staff = staffRepository.findById(staffId)
                .orElseThrow(() -> new ResourceNotFoundException("Staff member not found"));
        tenantAccessService.assertStrictlyHospitalStaff(staff.getHospitalId());
        String roleCode = req.roleCode().trim().toUpperCase();
        if ("SUPER_ADMIN".equals(roleCode) || "PATIENT".equals(roleCode)) {
            throw new ForbiddenException("Hospital Admin cannot assign " + roleCode + " role");
        }
        Role role = roleRepository.findByCode(roleCode)
                .orElseThrow(() -> new BusinessException("Unknown role: " + roleCode));
        userRepository.findById(staff.getUserId()).ifPresent(u -> {
            u.setRoles(new HashSet<>(Set.of(role)));
            u.setFullName(req.fullName().trim());
            u.setPhone(req.phone());
            userRepository.save(u);
        });
        staff.setDepartmentId(req.departmentId());
        staff.setStaffType(req.staffType() != null ? req.staffType() : roleCode);
        staff.setEnabledModules(req.enabledModules());
        staff.setCustomPermissions(req.customPermissions());
        staff.setRestrictPatientRecords(req.restrictPatientRecords());
        return staffRepository.save(staff);
    }

    @Transactional
    public HospitalStaff setStaffActive(UUID staffId, boolean active) {
        HospitalStaff staff = staffRepository.findById(staffId)
                .orElseThrow(() -> new ResourceNotFoundException("Staff not found"));
        tenantAccessService.assertStrictlyHospitalStaff(staff.getHospitalId());
        staff.setActive(active);
        userRepository.findById(staff.getUserId()).ifPresent(u -> {
            u.setStatus(active ? "ACTIVE" : "INACTIVE");
            userRepository.save(u);
        });
        return staffRepository.save(staff);
    }

    // Facilities
    @Transactional(readOnly = true)
    public List<HospitalFacility> listFacilities() {
        return facilityRepository.findByHospitalIdOrderByNameAsc(tenantAccessService.requireCurrentHospitalId());
    }

    @Transactional
    public HospitalFacility createFacility(FacilityRequest req) {
        UUID hospitalId = tenantAccessService.requireCurrentHospitalId();
        HospitalFacility f = new HospitalFacility();
        f.setHospitalId(hospitalId);
        f.setFacilityCode(req.code().trim().toUpperCase());
        applyFacilityFields(f, req);
        f.setActive(true);
        f = facilityRepository.save(f);
        auditService.log(hospitalId, "FACILITY_CREATED", "FACILITY", f.getId().toString(), "SUCCESS", f.getName());
        return f;
    }

    @Transactional
    public HospitalFacility updateFacility(UUID facilityId, FacilityRequest req) {
        HospitalFacility f = facilityRepository.findById(facilityId)
                .orElseThrow(() -> new ResourceNotFoundException("Facility not found"));
        tenantAccessService.assertStrictlyHospitalStaff(f.getHospitalId());
        f.setFacilityCode(req.code().trim().toUpperCase());
        applyFacilityFields(f, req);
        return facilityRepository.save(f);
    }

    @Transactional
    public HospitalFacility setFacilityActive(UUID facilityId, boolean active) {
        HospitalFacility f = facilityRepository.findById(facilityId)
                .orElseThrow(() -> new ResourceNotFoundException("Facility not found"));
        tenantAccessService.assertStrictlyHospitalStaff(f.getHospitalId());
        f.setActive(active);
        return facilityRepository.save(f);
    }

    private User createTenantUser(UUID hospitalId, String email, String fullName, String phone, String password, String roleCode) {
        String normalizedEmail = email.trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("User email already exists: " + normalizedEmail);
        }
        Role role = roleRepository.findByCode(roleCode)
                .orElseThrow(() -> new BusinessException("Invalid role: " + roleCode));
        User user = new User();
        user.setHospitalId(hospitalId);
        user.setEmail(normalizedEmail);
        user.setFullName(fullName.trim());
        user.setPhone(phone);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setStatus("ACTIVE");
        user.setRoles(new HashSet<>(Set.of(role)));
        return userRepository.save(user);
    }

    private void applyDoctorFields(Doctor doc, DoctorRequest req) {
        doc.setFullName(req.fullName().trim());
        doc.setProfilePhotoUrl(req.profilePhotoUrl());
        doc.setQualification(req.qualification().trim());
        doc.setSpecialization(req.specialization().trim());
        doc.setExperienceYears(req.experienceYears());
        doc.setConsultationType(req.consultationType() != null ? req.consultationType() : "IN_PERSON");
        doc.setAvailableDays(req.availableDays() != null ? req.availableDays() : "MON,TUE,WED,THU,FRI,SAT");
        doc.setWorkingHours(req.workingHours() != null ? req.workingHours() : "09:00-17:00");
        doc.setAppointmentDurationMinutes(req.appointmentDurationMinutes() > 0 ? req.appointmentDurationMinutes() : 15);
        doc.setDailyTokenLimit(req.dailyTokenLimit() > 0 ? req.dailyTokenLimit() : 30);
        doc.setConsultationFee(req.consultationFee() != null ? req.consultationFee() : BigDecimal.ZERO);
        doc.setEngagementType(req.engagementType() != null ? req.engagementType() : "IN_HOSPITAL");
    }

    private void applyFacilityFields(HospitalFacility f, FacilityRequest req) {
        f.setName(req.name().trim());
        f.setFacilityType(req.facilityType().trim().toUpperCase());
        f.setDescription(req.description());
        f.setScheduleSummary(req.scheduleSummary());
        f.setBookingStartTime(req.bookingStartTime() != null ? req.bookingStartTime() : LocalTime.of(8, 0));
        f.setBookingEndTime(req.bookingEndTime() != null ? req.bookingEndTime() : LocalTime.of(20, 0));
        f.setDailyTokenLimit(req.dailyTokenLimit() > 0 ? req.dailyTokenLimit() : 50);
        f.setWalkInAllowed(req.walkInAllowed());
        f.setOnlineBookingAllowed(req.onlineBookingAllowed());
        f.setFee(req.fee() != null ? req.fee() : BigDecimal.ZERO);
    }
}
