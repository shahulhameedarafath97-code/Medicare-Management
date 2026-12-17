package com.mednexus.healthcare.platform;

import com.mednexus.healthcare.ai.AiUsageLogRepository;
import com.mednexus.healthcare.auth.*;
import com.mednexus.healthcare.common.*;
import com.mednexus.healthcare.hospital.*;
import com.mednexus.healthcare.lab.LabOrderRepository;
import com.mednexus.healthcare.patient.PatientRepository;
import com.mednexus.healthcare.scan.ScanOrderRepository;
import com.mednexus.healthcare.token.AppointmentRepository;
import com.mednexus.healthcare.token.TokenRepository;
import jakarta.validation.constraints.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
public class SuperAdminService {

    public record CreateHospitalRequest(
            @NotBlank String name,
            @NotBlank String hospitalType,
            @NotBlank String address,
            @NotBlank String city,
            @NotBlank String state,
            @NotBlank String country,
            @NotBlank String phone,
            @NotBlank @Email String email,
            String logoUrl,
            @NotBlank String registrationNumber,
            String openingHours,
            String emergencyContact,
            String description
    ) {}

    public record AssignHospitalAdminRequest(
            @NotBlank String fullName,
            @NotBlank @Email String email,
            String phone,
            @NotBlank @Size(min = 8) String password
    ) {}

    public record CreatePlatformAdminRequest(
            @NotBlank String fullName,
            @NotBlank @Email String email,
            String phone,
            @NotBlank @Size(min = 8) String password
    ) {}

    public record ResetPasswordRequest(@NotBlank @Size(min = 8) String newPassword) {}

    public record UpdateSettingRequest(@NotBlank String settingValue) {}

    public record DashboardStats(
            long totalHospitals,
            long activeHospitals,
            long inactiveHospitals,
            long suspendedHospitals,
            long totalPatients,
            long totalDoctors,
            long totalHospitalStaff,
            long totalAppointments,
            long totalTokenBookings,
            long totalLabOrders,
            long totalScanOrders,
            long aiUsageCount,
            List<Map<String, Object>> hospitalRegistrationAnalytics,
            List<AuditLog> recentActivity
    ) {}

    private final HospitalRepository hospitalRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;
    private final NurseRepository nurseRepository;
    private final HospitalStaffRepository staffRepository;
    private final AppointmentRepository appointmentRepository;
    private final TokenRepository tokenRepository;
    private final LabOrderRepository labOrderRepository;
    private final ScanOrderRepository scanOrderRepository;
    private final AiUsageLogRepository aiUsageLogRepository;
    private final AuditLogRepository auditLogRepository;
    private final PlatformSettingRepository settingRepository;
    private final SubscriptionPlanRepository subscriptionPlanRepository;
    private final LoginAttemptRepository loginAttemptRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public SuperAdminService(
            HospitalRepository hospitalRepository,
            UserRepository userRepository,
            RoleRepository roleRepository,
            PatientRepository patientRepository,
            DoctorRepository doctorRepository,
            NurseRepository nurseRepository,
            HospitalStaffRepository staffRepository,
            AppointmentRepository appointmentRepository,
            TokenRepository tokenRepository,
            LabOrderRepository labOrderRepository,
            ScanOrderRepository scanOrderRepository,
            AiUsageLogRepository aiUsageLogRepository,
            AuditLogRepository auditLogRepository,
            PlatformSettingRepository settingRepository,
            SubscriptionPlanRepository subscriptionPlanRepository,
            LoginAttemptRepository loginAttemptRepository,
            PasswordEncoder passwordEncoder,
            AuditService auditService
    ) {
        this.hospitalRepository = hospitalRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.patientRepository = patientRepository;
        this.doctorRepository = doctorRepository;
        this.nurseRepository = nurseRepository;
        this.staffRepository = staffRepository;
        this.appointmentRepository = appointmentRepository;
        this.tokenRepository = tokenRepository;
        this.labOrderRepository = labOrderRepository;
        this.scanOrderRepository = scanOrderRepository;
        this.aiUsageLogRepository = aiUsageLogRepository;
        this.auditLogRepository = auditLogRepository;
        this.settingRepository = settingRepository;
        this.subscriptionPlanRepository = subscriptionPlanRepository;
        this.loginAttemptRepository = loginAttemptRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public DashboardStats getDashboardStats() {
        List<Hospital> hospitals = hospitalRepository.findAllByOrderByCreatedAtDesc();
        long active = hospitals.stream().filter(h -> "ACTIVE".equals(h.getStatus())).count();
        long inactive = hospitals.stream().filter(h -> "INACTIVE".equals(h.getStatus())).count();
        long suspended = hospitals.stream().filter(h -> "SUSPENDED".equals(h.getStatus())).count();

        Map<String, Long> byCity = new LinkedHashMap<>();
        for (Hospital h : hospitals) {
            byCity.merge(h.getCity(), 1L, Long::sum);
        }
        List<Map<String, Object>> analytics = byCity.entrySet().stream()
                .map(e -> Map.<String, Object>of("city", e.getKey(), "count", e.getValue()))
                .toList();

        long totalStaff = nurseRepository.count() + staffRepository.count();

        return new DashboardStats(
                hospitals.size(),
                active,
                inactive,
                suspended,
                patientRepository.count(),
                doctorRepository.count(),
                totalStaff,
                appointmentRepository.count(),
                tokenRepository.count(),
                labOrderRepository.count(),
                scanOrderRepository.count(),
                aiUsageLogRepository.count(),
                analytics,
                auditLogRepository.findTop100ByOrderByCreatedAtDesc().stream().limit(15).toList()
        );
    }

    @Transactional(readOnly = true)
    public List<Hospital> listHospitals() {
        return hospitalRepository.findAllByOrderByCreatedAtDesc();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getHospitalProfile(UUID hospitalId) {
        Hospital h = hospitalRepository.findById(hospitalId)
                .orElseThrow(() -> new ResourceNotFoundException("Hospital not found"));
        List<User> admins = userRepository.findByHospitalIdOrderByCreatedAtDesc(hospitalId).stream()
                .filter(u -> u.getRoles().stream().anyMatch(r -> "HOSPITAL_ADMIN".equals(r.getCode())))
                .toList();
        List<AuditLog> activity = auditLogRepository.findTop100ByHospitalIdOrderByCreatedAtDesc(hospitalId);
        return Map.of(
                "hospital", h,
                "admins", admins.stream().map(this::toSafeUserView).toList(),
                "doctorCount", doctorRepository.countByHospitalId(hospitalId),
                "staffCount", userRepository.countByHospitalId(hospitalId),
                "activity", activity
        );
    }

    @Transactional
    public Hospital createHospital(CreateHospitalRequest req) {
        Hospital h = new Hospital();
        h.setHospitalCode(CodeGenerator.nextCode("HOSP"));
        applyHospitalFields(h, req);
        h.setStatus("ACTIVE");
        h = hospitalRepository.save(h);
        auditService.log(h.getId(), "HOSPITAL_CREATED", "HOSPITAL", h.getId().toString(), "SUCCESS",
                "Created hospital " + h.getName() + " (" + h.getHospitalCode() + ")");
        return h;
    }

    @Transactional
    public Hospital updateHospital(UUID hospitalId, CreateHospitalRequest req) {
        Hospital h = hospitalRepository.findById(hospitalId)
                .orElseThrow(() -> new ResourceNotFoundException("Hospital not found"));
        applyHospitalFields(h, req);
        h = hospitalRepository.save(h);
        auditService.log(h.getId(), "HOSPITAL_UPDATED", "HOSPITAL", h.getId().toString(), "SUCCESS",
                "Updated hospital " + h.getName());
        return h;
    }

    @Transactional
    public Hospital changeHospitalStatus(UUID hospitalId, String status) {
        if (!List.of("ACTIVE", "INACTIVE", "SUSPENDED").contains(status)) {
            throw new BusinessException("Invalid hospital status: " + status);
        }
        Hospital h = hospitalRepository.findById(hospitalId)
                .orElseThrow(() -> new ResourceNotFoundException("Hospital not found"));
        h.setStatus(status);
        h = hospitalRepository.save(h);
        auditService.log(h.getId(), "HOSPITAL_STATUS_" + status, "HOSPITAL", h.getId().toString(), "SUCCESS",
                "Changed hospital status to " + status);
        return h;
    }

    @Transactional
    public Map<String, Object> assignHospitalAdmin(UUID hospitalId, AssignHospitalAdminRequest req) {
        Hospital h = hospitalRepository.findById(hospitalId)
                .orElseThrow(() -> new ResourceNotFoundException("Hospital not found"));
        String email = req.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("A user with this email already exists");
        }
        Role role = roleRepository.findByCode("HOSPITAL_ADMIN")
                .orElseThrow(() -> new IllegalStateException("HOSPITAL_ADMIN role missing"));

        User user = new User();
        user.setHospitalId(h.getId());
        user.setEmail(email);
        user.setFullName(req.fullName().trim());
        user.setPhone(req.phone());
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setStatus("ACTIVE");
        user.setRoles(Set.of(role));
        user = userRepository.save(user);

        auditService.log(h.getId(), "HOSPITAL_ADMIN_ASSIGNED", "USER", user.getId().toString(), "SUCCESS",
                "Assigned hospital admin " + user.getEmail() + " to " + h.getName());
        return toSafeUserView(user);
    }

    @Transactional
    public Map<String, Object> createPlatformAdmin(CreatePlatformAdminRequest req) {
        String email = req.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("A user with this email already exists");
        }
        Role role = roleRepository.findByCode("SUPER_ADMIN")
                .orElseThrow(() -> new IllegalStateException("SUPER_ADMIN role missing"));

        User user = new User();
        user.setEmail(email);
        user.setFullName(req.fullName().trim());
        user.setPhone(req.phone());
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setStatus("ACTIVE");
        user.setRoles(Set.of(role));
        user = userRepository.save(user);

        auditService.log(null, "PLATFORM_ADMIN_CREATED", "USER", user.getId().toString(), "SUCCESS",
                "Created platform admin " + user.getEmail());
        return toSafeUserView(user);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listPlatformAndHospitalAdmins() {
        return userRepository.findByRoleCodes(List.of("SUPER_ADMIN", "HOSPITAL_ADMIN"))
                .stream()
                .map(this::toSafeUserView)
                .toList();
    }

    @Transactional
    public Map<String, Object> updateAccountStatus(UUID userId, String status) {
        if (!List.of("ACTIVE", "INACTIVE", "SUSPENDED").contains(status)) {
            throw new BusinessException("Invalid status");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        user.setStatus(status);
        user = userRepository.save(user);
        auditService.log(user.getHospitalId(), "USER_STATUS_" + status, "USER", user.getId().toString(), "SUCCESS",
                "Updated user status to " + status);
        return toSafeUserView(user);
    }

    @Transactional
    public void resetUserPassword(UUID userId, String newPassword) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        userRepository.save(user);
        auditService.log(user.getHospitalId(), "ADMIN_PASSWORD_RESET", "USER", user.getId().toString(), "SUCCESS",
                "Password reset by Super Admin for " + user.getEmail());
    }

    @Transactional(readOnly = true)
    public List<Role> listRoles() {
        return roleRepository.findAll();
    }

    @Transactional(readOnly = true)
    public List<PlatformSetting> listSettings() {
        return settingRepository.findAllByOrderByCategoryAscSettingKeyAsc();
    }

    @Transactional
    public PlatformSetting updateSetting(String key, String value) {
        PlatformSetting setting = settingRepository.findById(key)
                .orElseThrow(() -> new ResourceNotFoundException("Setting not found: " + key));
        setting.setSettingValue(value);
        setting = settingRepository.save(setting);
        auditService.log(null, "PLATFORM_SETTING_UPDATED", "SETTING", key, "SUCCESS", "Set to " + value);
        return setting;
    }

    @Transactional(readOnly = true)
    public List<AuditLog> listAuditLogs() {
        return auditLogRepository.findTop100ByOrderByCreatedAtDesc();
    }

    @Transactional(readOnly = true)
    public List<LoginAttempt> listRecentLoginAttempts() {
        return loginAttemptRepository.findTop50ByOrderByAttemptedAtDesc();
    }

    @Transactional(readOnly = true)
    public List<SubscriptionPlan> listSubscriptionPlans() {
        return subscriptionPlanRepository.findAllByOrderByTierAsc();
    }

    private void applyHospitalFields(Hospital h, CreateHospitalRequest req) {
        h.setName(req.name().trim());
        h.setHospitalType(req.hospitalType().trim());
        h.setAddress(req.address().trim());
        h.setCity(req.city().trim());
        h.setState(req.state().trim());
        h.setCountry(req.country().trim());
        h.setPhone(req.phone().trim());
        h.setEmail(req.email().trim().toLowerCase());
        h.setLogoUrl(req.logoUrl());
        h.setRegistrationNumber(req.registrationNumber().trim());
        h.setOpeningHours(req.openingHours());
        h.setEmergencyContact(req.emergencyContact());
        h.setDescription(req.description());
    }

    private Map<String, Object> toSafeUserView(User u) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", u.getId());
        map.put("hospitalId", u.getHospitalId());
        map.put("email", u.getEmail());
        map.put("fullName", u.getFullName());
        map.put("phone", u.getPhone());
        map.put("status", u.getStatus());
        map.put("lastLoginAt", u.getLastLoginAt());
        map.put("createdAt", u.getCreatedAt());
        map.put("roles", u.getRoles().stream().map(Role::getCode).toList());
        return map;
    }
}
