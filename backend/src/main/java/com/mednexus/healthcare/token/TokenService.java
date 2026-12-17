package com.mednexus.healthcare.token;

import com.mednexus.healthcare.common.*;
import com.mednexus.healthcare.hospital.*;
import com.mednexus.healthcare.notification.NotificationService;
import com.mednexus.healthcare.patient.Patient;
import com.mednexus.healthcare.patient.PatientRepository;
import com.mednexus.healthcare.patient.PatientService;
import com.mednexus.healthcare.platform.AuditService;
import com.mednexus.healthcare.security.TenantAccessService;
import com.mednexus.healthcare.security.UserPrincipal;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class TokenService {

    private static final List<String> TERMINAL_STATUSES = List.of("CANCELLED", "COMPLETED", "NO_SHOW");
    private static final List<String> ACTIVE_QUEUE_STATUSES = List.of("BOOKED", "CONFIRMED", "CHECKED_IN", "WAITING", "IN_PROGRESS");

    public record BookTokenRequest(
            UUID hospitalId,
            UUID patientId,
            String globalPatientId,
            @NotBlank String targetType, // DOCTOR_CONSULTATION, NURSE, LABORATORY, SCAN_CENTRE, PHARMACY, FACILITY
            @NotNull UUID targetId,
            UUID departmentId,
            @NotNull LocalDate appointmentDate,
            LocalTime appointmentTime,
            String bookingChannel, // RECEPTION_WALK_IN, MOBILE_APP, WEB_PORTAL
            String reason
    ) {}

    public record TokenAvailabilityDto(
            UUID hospitalId,
            String targetType,
            UUID targetId,
            String targetName,
            LocalDate date,
            int dailyLimit,
            int bookedCount,
            int remainingCount,
            int nextTokenNumber
    ) {}

    public record TokenDetailDto(
            Token token,
            String hospitalName,
            String patientName,
            String globalPatientId,
            String targetName,
            String appointmentCode
    ) {}

    private final TokenRepository tokenRepository;
    private final TokenCounterRepository counterRepository;
    private final AppointmentRepository appointmentRepository;
    private final HospitalRepository hospitalRepository;
    private final DoctorRepository doctorRepository;
    private final NurseRepository nurseRepository;
    private final HospitalFacilityRepository facilityRepository;
    private final PatientRepository patientRepository;
    private final PatientService patientService;
    private final NotificationService notificationService;
    private final TokenStreamService tokenStreamService;
    private final TenantAccessService tenantAccessService;
    private final AuditService auditService;
    private final TransactionTemplate transactionTemplate;

    private final Map<String, Object> counterInitLocks = new ConcurrentHashMap<>();

    public TokenService(
            TokenRepository tokenRepository,
            TokenCounterRepository counterRepository,
            AppointmentRepository appointmentRepository,
            HospitalRepository hospitalRepository,
            DoctorRepository doctorRepository,
            NurseRepository nurseRepository,
            HospitalFacilityRepository facilityRepository,
            PatientRepository patientRepository,
            PatientService patientService,
            NotificationService notificationService,
            TokenStreamService tokenStreamService,
            TenantAccessService tenantAccessService,
            AuditService auditService,
            PlatformTransactionManager transactionManager
    ) {
        this.tokenRepository = tokenRepository;
        this.counterRepository = counterRepository;
        this.appointmentRepository = appointmentRepository;
        this.hospitalRepository = hospitalRepository;
        this.doctorRepository = doctorRepository;
        this.nurseRepository = nurseRepository;
        this.facilityRepository = facilityRepository;
        this.patientRepository = patientRepository;
        this.patientService = patientService;
        this.notificationService = notificationService;
        this.tokenStreamService = tokenStreamService;
        this.tenantAccessService = tenantAccessService;
        this.auditService = auditService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    public TokenDetailDto bookAppointmentAndToken(BookTokenRequest req, UserPrincipal principal) {
        UUID hospitalId = resolveHospitalId(req, principal);
        String targetType = req.targetType().trim().toUpperCase();
        String lockKey = hospitalId + "|" + targetType + "|" + req.targetId() + "|" + req.appointmentDate();
        Object mutex = counterInitLocks.computeIfAbsent(lockKey, k -> new Object());

        synchronized (mutex) {
            return transactionTemplate.execute(status -> bookInternal(req, principal, hospitalId, targetType));
        }
    }

    private TokenDetailDto bookInternal(BookTokenRequest req, UserPrincipal principal, UUID hospitalId, String targetType) {
        Hospital hospital = hospitalRepository.findById(hospitalId)
                .orElseThrow(() -> new ResourceNotFoundException("Hospital not found"));
        if (!"ACTIVE".equalsIgnoreCase(hospital.getStatus())) {
            throw new BusinessException("Hospital is currently not accepting bookings");
        }

        Patient patient = resolvePatient(req, principal);
        TargetMeta meta = resolveTarget(hospitalId, targetType, req.targetId(), req.bookingChannel());

        if (tokenRepository.existsByHospitalIdAndTargetTypeAndTargetIdAndPatientIdAndAppointmentDateAndStatusNotIn(
                hospitalId, targetType, req.targetId(), patient.getId(), req.appointmentDate(), List.of("CANCELLED", "COMPLETED", "NO_SHOW"))) {
            throw new ConflictException("Patient already has an active token for this service on " + req.appointmentDate());
        }

        String channel = (req.bookingChannel() != null && !req.bookingChannel().isBlank())
                ? req.bookingChannel().trim().toUpperCase()
                : (principal.hasRole("PATIENT") ? "MOBILE_APP" : "RECEPTION_WALK_IN");

        // Ensure patient has a HospitalPatient registration at this hospital (multi-hospital without duplicating Global Patient ID)
        patientService.ensureHospitalPatientLink(hospitalId, patient.getId(), channel);

        // Atomic counter increment with pessimistic DB lock + per-target mutex for safe lazy initialization
        int nextTokenNumber = allocateNextTokenNumber(hospitalId, targetType, req.targetId(), req.appointmentDate(), meta.dailyLimit());

        Appointment appointment = new Appointment();
        appointment.setAppointmentCode(CodeGenerator.nextCode("APT"));
        appointment.setHospitalId(hospitalId);
        appointment.setPatientId(patient.getId());
        appointment.setDepartmentId(req.departmentId() != null ? req.departmentId() : meta.departmentId());
        appointment.setDoctorId("DOCTOR_CONSULTATION".equals(targetType) ? req.targetId() : null);
        appointment.setFacilityId(meta.facilityId());
        appointment.setAppointmentDate(req.appointmentDate());
        appointment.setAppointmentTime(req.appointmentTime());
        appointment.setBookingChannel(channel);
        appointment.setAppointmentType(targetType);
        appointment.setReason(req.reason());
        appointment.setStatus("CONFIRMED");
        appointment.setCreatedByUserId(principal.getUserId());
        appointment = appointmentRepository.save(appointment);

        int activeAhead = (int) tokenRepository.countByHospitalIdAndTargetTypeAndTargetIdAndAppointmentDateAndStatusNotIn(
                hospitalId, targetType, req.targetId(), req.appointmentDate(), TERMINAL_STATUSES);

        Token token = new Token();
        token.setTokenCode(CodeGenerator.nextCode("TKN"));
        token.setTokenNumber(nextTokenNumber);
        token.setHospitalId(hospitalId);
        token.setDepartmentId(appointment.getDepartmentId());
        token.setDoctorId(appointment.getDoctorId());
        token.setFacilityId(appointment.getFacilityId());
        token.setPatientId(patient.getId());
        token.setAppointmentId(appointment.getId());
        token.setTargetType(targetType);
        token.setTargetId(req.targetId());
        token.setAppointmentDate(req.appointmentDate());
        token.setBookingType(channel);
        token.setStatus("BOOKED");
        token.setQueuePosition(activeAhead + 1);
        token.setCreatedByUserId(principal.getUserId());
        token = tokenRepository.save(token);

        auditService.log(hospitalId, "TOKEN_BOOKED", "TOKEN", token.getTokenCode(), "SUCCESS",
                "Token #" + token.getTokenNumber() + " booked via " + channel + " for " + patient.getGlobalPatientId());

        notificationService.notifyUser(hospitalId, patient.getUserId(), "TOKEN_GENERATED",
                "Token #" + token.getTokenNumber() + " Confirmed",
                "Your token #" + token.getTokenNumber() + " at " + hospital.getName() + " (" + meta.name() + ") for " + req.appointmentDate() + " is booked.");

        TokenDetailDto detail = new TokenDetailDto(token, hospital.getName(), patient.getFullName(),
                patient.getGlobalPatientId(), meta.name(), appointment.getAppointmentCode());
        tokenStreamService.broadcastQueueUpdate(hospitalId, Map.of(
                "type", "TOKEN_BOOKED",
                "targetType", targetType,
                "targetId", req.targetId(),
                "date", req.appointmentDate().toString(),
                "tokenNumber", token.getTokenNumber()
        ));
        return detail;
    }

    @Transactional(readOnly = true)
    public TokenAvailabilityDto getAvailability(UUID hospitalId, String targetType, UUID targetId, LocalDate date) {
        String normalizedType = targetType.trim().toUpperCase();
        TargetMeta meta = resolveTarget(hospitalId, normalizedType, targetId, "MOBILE_APP");
        Optional<TokenCounter> counter = counterRepository.findByHospitalIdAndTargetTypeAndTargetIdAndTokenDate(
                hospitalId, normalizedType, targetId, date);
        int issued = counter.map(TokenCounter::getLastTokenNumber).orElse(0);
        int activeBooked = (int) tokenRepository.countByHospitalIdAndTargetTypeAndTargetIdAndAppointmentDateAndStatusNotIn(
                hospitalId, normalizedType, targetId, date, List.of("CANCELLED"));
        int remaining = Math.max(0, meta.dailyLimit() - activeBooked);
        return new TokenAvailabilityDto(
                hospitalId, normalizedType, targetId, meta.name(), date,
                meta.dailyLimit(), activeBooked, remaining, issued + 1
        );
    }

    @Transactional(readOnly = true)
    public List<TokenDetailDto> listHospitalQueue(LocalDate date, String targetType, UUID targetId) {
        UUID hospitalId = tenantAccessService.requireCurrentHospitalId();
        LocalDate effectiveDate = date != null ? date : LocalDate.now();
        List<Token> tokens = (targetType != null && targetId != null)
                ? tokenRepository.findByHospitalIdAndTargetTypeAndTargetIdAndAppointmentDateOrderByTokenNumberAsc(
                        hospitalId, targetType.toUpperCase(), targetId, effectiveDate)
                : tokenRepository.findByHospitalIdAndAppointmentDateOrderByTokenNumberAsc(hospitalId, effectiveDate);
        return tokens.stream().map(this::toDetailDto).toList();
    }

    @Transactional(readOnly = true)
    public List<TokenDetailDto> listMyTokens(UserPrincipal principal) {
        Patient patient = patientService.getMyProfile(principal);
        return tokenRepository.findByPatientIdOrderByAppointmentDateDescCreatedAtDesc(patient.getId())
                .stream().map(this::toDetailDto).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listMyAppointments(UserPrincipal principal) {
        Patient patient = patientService.getMyProfile(principal);
        return appointmentRepository.findByPatientIdOrderByAppointmentDateDescCreatedAtDesc(patient.getId())
                .stream().map(a -> {
                    String hospName = hospitalRepository.findById(a.getHospitalId()).map(Hospital::getName).orElse("Hospital");
                    String doctorName = a.getDoctorId() != null
                            ? doctorRepository.findById(a.getDoctorId()).map(Doctor::getFullName).orElse("Doctor")
                            : (a.getFacilityId() != null
                            ? facilityRepository.findById(a.getFacilityId()).map(HospitalFacility::getName).orElse("Facility")
                            : a.getAppointmentType());
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("appointment", a);
                    m.put("hospitalName", hospName);
                    m.put("targetName", doctorName);
                    return m;
                }).toList();
    }

    @Transactional
    public TokenDetailDto updateTokenStatus(UUID tokenId, String newStatus, UserPrincipal principal) {
        Token token = tokenRepository.findById(tokenId)
                .orElseThrow(() -> new ResourceNotFoundException("Token not found"));

        String status = newStatus.trim().toUpperCase();
        if (!List.of("BOOKED", "CONFIRMED", "CHECKED_IN", "WAITING", "IN_PROGRESS", "COMPLETED", "CANCELLED", "NO_SHOW").contains(status)) {
            throw new BusinessException("Invalid token status: " + status);
        }

        if (principal.hasRole("PATIENT")) {
            Patient p = patientService.getMyProfile(principal);
            if (!token.getPatientId().equals(p.getId())) {
                throw new ForbiddenException("Cannot update another patient's token");
            }
            if (!"CANCELLED".equals(status)) {
                throw new ForbiddenException("Patients may only cancel their own bookings");
            }
        } else {
            tenantAccessService.assertStrictlyHospitalStaff(token.getHospitalId());
        }

        token.setStatus(status);
        token = tokenRepository.save(token);

        if (token.getAppointmentId() != null) {
            appointmentRepository.findById(token.getAppointmentId()).ifPresent(a -> {
                a.setStatus(status);
                appointmentRepository.save(a);
            });
        }

        recalculateQueuePositions(token.getHospitalId(), token.getTargetType(), token.getTargetId(), token.getAppointmentDate());

        Patient patient = patientRepository.findById(token.getPatientId()).orElse(null);
        if (patient != null) {
            notificationService.notifyUser(token.getHospitalId(), patient.getUserId(), "TOKEN_POSITION_UPDATED",
                    "Token #" + token.getTokenNumber() + " Status: " + status,
                    "Your token #" + token.getTokenNumber() + " status is now " + status + ".");
        }

        tokenStreamService.broadcastQueueUpdate(token.getHospitalId(), Map.of(
                "type", "TOKEN_STATUS_UPDATED",
                "tokenId", token.getId(),
                "status", status
        ));

        return toDetailDto(tokenRepository.findById(token.getId()).orElse(token));
    }

    private int allocateNextTokenNumber(UUID hospitalId, String targetType, UUID targetId, LocalDate date, int dailyLimit) {
        String lockKey = hospitalId + "|" + targetType + "|" + targetId + "|" + date;
        Object mutex = counterInitLocks.computeIfAbsent(lockKey, k -> new Object());
        synchronized (mutex) {
            TokenCounter counter = counterRepository.findLockedCounter(hospitalId, targetType, targetId, date)
                    .orElseGet(() -> {
                        TokenCounter tc = new TokenCounter();
                        tc.setHospitalId(hospitalId);
                        tc.setTargetType(targetType);
                        tc.setTargetId(targetId);
                        tc.setTokenDate(date);
                        tc.setLastTokenNumber(0);
                        tc.setDailyLimit(dailyLimit);
                        return counterRepository.saveAndFlush(tc);
                    });

            long activeBooked = tokenRepository.countByHospitalIdAndTargetTypeAndTargetIdAndAppointmentDateAndStatusNotIn(
                    hospitalId, targetType, targetId, date, List.of("CANCELLED"));
            if (activeBooked >= dailyLimit || counter.getLastTokenNumber() >= dailyLimit) {
                throw new ConflictException("Daily token limit (" + dailyLimit + ") has been reached for " + date);
            }

            int next = counter.getLastTokenNumber() + 1;
            counter.setLastTokenNumber(next);
            counter.setDailyLimit(dailyLimit);
            counterRepository.saveAndFlush(counter);
            return next;
        }
    }

    private void recalculateQueuePositions(UUID hospitalId, String targetType, UUID targetId, LocalDate date) {
        List<Token> tokens = tokenRepository.findByHospitalIdAndTargetTypeAndTargetIdAndAppointmentDateOrderByTokenNumberAsc(
                hospitalId, targetType, targetId, date);
        int pos = 1;
        for (Token t : tokens) {
            if (ACTIVE_QUEUE_STATUSES.contains(t.getStatus())) {
                t.setQueuePosition(pos++);
            } else {
                t.setQueuePosition(0);
            }
        }
        tokenRepository.saveAll(tokens);
    }

    private UUID resolveHospitalId(BookTokenRequest req, UserPrincipal principal) {
        if (principal.hasRole("PATIENT")) {
            if (req.hospitalId() == null) {
                throw new BusinessException("Hospital ID is required for patient booking");
            }
            return req.hospitalId();
        }
        UUID staffHospitalId = tenantAccessService.requireCurrentHospitalId();
        if (req.hospitalId() != null && !req.hospitalId().equals(staffHospitalId)) {
            throw new ForbiddenException("Staff cannot book tokens for another hospital");
        }
        return staffHospitalId;
    }

    private Patient resolvePatient(BookTokenRequest req, UserPrincipal principal) {
        if (principal.hasRole("PATIENT")) {
            return patientService.getMyProfile(principal);
        }
        if (req.patientId() != null) {
            return patientRepository.findById(req.patientId())
                    .orElseThrow(() -> new ResourceNotFoundException("Patient not found"));
        }
        if (req.globalPatientId() != null && !req.globalPatientId().isBlank()) {
            return patientRepository.findByGlobalPatientId(req.globalPatientId().trim().toUpperCase())
                    .orElseThrow(() -> new ResourceNotFoundException("Patient not found for Global ID: " + req.globalPatientId()));
        }
        throw new BusinessException("Patient ID or Global Patient ID is required");
    }

    private TargetMeta resolveTarget(UUID hospitalId, String targetType, UUID targetId, String channel) {
        if ("DOCTOR_CONSULTATION".equals(targetType)) {
            Doctor doc = doctorRepository.findById(targetId)
                    .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));
            if (!doc.getHospitalId().equals(hospitalId) || !doc.isActive()) {
                throw new BusinessException("Doctor is unavailable at this hospital");
            }
            return new TargetMeta("Dr. " + doc.getFullName(), doc.getDepartmentId(), null, doc.getDailyTokenLimit());
        }
        if ("NURSE".equals(targetType)) {
            Nurse nurse = nurseRepository.findById(targetId)
                    .orElseThrow(() -> new ResourceNotFoundException("Nurse not found"));
            if (!nurse.getHospitalId().equals(hospitalId) || !nurse.isActive()) {
                throw new BusinessException("Nurse is unavailable at this hospital");
            }
            return new TargetMeta(nurse.getFullName(), nurse.getDepartmentId(), null, 50);
        }
        HospitalFacility facility = facilityRepository.findById(targetId)
                .orElseThrow(() -> new ResourceNotFoundException("Facility not found"));
        if (!facility.getHospitalId().equals(hospitalId) || !facility.isActive()) {
            throw new BusinessException("Facility is unavailable at this hospital");
        }
        boolean isWalkIn = channel != null && channel.toUpperCase().contains("WALK_IN");
        if (isWalkIn && !facility.isWalkInAllowed()) {
            throw new BusinessException("Walk-in booking is disabled for this facility");
        }
        if (!isWalkIn && !facility.isOnlineBookingAllowed()) {
            throw new BusinessException("Online booking is disabled for this facility");
        }
        return new TargetMeta(facility.getName(), null, facility.getId(), facility.getDailyTokenLimit());
    }

    private TokenDetailDto toDetailDto(Token t) {
        String hospName = hospitalRepository.findById(t.getHospitalId()).map(Hospital::getName).orElse("Hospital");
        Patient p = patientRepository.findById(t.getPatientId()).orElse(null);
        String targetName = t.getTargetType();
        if (t.getDoctorId() != null) {
            targetName = doctorRepository.findById(t.getDoctorId()).map(d -> "Dr. " + d.getFullName()).orElse("Doctor");
        } else if (t.getFacilityId() != null) {
            targetName = facilityRepository.findById(t.getFacilityId()).map(HospitalFacility::getName).orElse("Facility");
        }
        String aptCode = t.getAppointmentId() != null
                ? appointmentRepository.findById(t.getAppointmentId()).map(Appointment::getAppointmentCode).orElse(null)
                : null;
        return new TokenDetailDto(
                t, hospName,
                p != null ? p.getFullName() : "Patient",
                p != null ? p.getGlobalPatientId() : "",
                targetName,
                aptCode
        );
    }

    private record TargetMeta(String name, UUID departmentId, UUID facilityId, int dailyLimit) {}
}
