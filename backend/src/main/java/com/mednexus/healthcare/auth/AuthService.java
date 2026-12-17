package com.mednexus.healthcare.auth;

import com.mednexus.healthcare.common.*;
import com.mednexus.healthcare.config.AppProperties;
import com.mednexus.healthcare.patient.Patient;
import com.mednexus.healthcare.patient.PatientIdentityHelper;
import com.mednexus.healthcare.patient.PatientRepository;
import com.mednexus.healthcare.platform.AuditService;
import com.mednexus.healthcare.security.JwtService;
import com.mednexus.healthcare.security.UserPrincipal;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class AuthService {

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final int LOCKOUT_MINUTES = 15;

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final LoginAttemptRepository loginAttemptRepository;
    private final PatientRepository patientRepository;
    private final PatientIdentityHelper patientIdentityHelper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AppProperties appProperties;
    private final AuditService auditService;

    public AuthService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            RefreshTokenRepository refreshTokenRepository,
            LoginAttemptRepository loginAttemptRepository,
            PatientRepository patientRepository,
            PatientIdentityHelper patientIdentityHelper,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            AppProperties appProperties,
            AuditService auditService
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.loginAttemptRepository = loginAttemptRepository;
        this.patientRepository = patientRepository;
        this.patientIdentityHelper = patientIdentityHelper;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.appProperties = appProperties;
        this.auditService = auditService;
    }

    @Transactional
    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest request, String ipAddress) {
        String email = request.email().trim().toLowerCase();
        User user = userRepository.findByEmailIgnoreCase(email).orElse(null);

        if (user == null) {
            recordLoginAttempt(email, ipAddress, false, "User not found");
            throw new BadCredentialsException("Invalid email or password");
        }

        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(Instant.now())) {
            recordLoginAttempt(email, ipAddress, false, "Account locked");
            throw new LockedException("Account is temporarily locked due to multiple failed login attempts");
        }

        if (!"ACTIVE".equalsIgnoreCase(user.getStatus())) {
            recordLoginAttempt(email, ipAddress, false, "Account status: " + user.getStatus());
            throw new ForbiddenException("Account is " + user.getStatus().toLowerCase());
        }

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            int attempts = user.getFailedLoginAttempts() + 1;
            user.setFailedLoginAttempts(attempts);
            if (attempts >= MAX_FAILED_ATTEMPTS) {
                user.setLockedUntil(Instant.now().plus(LOCKOUT_MINUTES, ChronoUnit.MINUTES));
            }
            userRepository.save(user);
            recordLoginAttempt(email, ipAddress, false, "Wrong password");
            throw new BadCredentialsException("Invalid email or password");
        }

        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        user.setLastLoginAt(Instant.now());
        userRepository.save(user);

        recordLoginAttempt(email, ipAddress, true, null);
        auditService.logExplicitActor(user.getHospitalId(), user.getId(), user.getEmail(),
                user.getRoles().stream().map(Role::getCode).collect(Collectors.joining(",")),
                "USER_LOGIN", "USER", user.getId().toString(), "SUCCESS", "User logged in", ipAddress);

        return issueTokensForUser(user);
    }

    @Transactional
    public AuthDtos.AuthResponse refresh(AuthDtos.RefreshRequest request) {
        String hash = sha256(request.refreshToken());
        RefreshToken existing = refreshTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> new BusinessException("Invalid refresh token"));

        if (existing.isRevoked() || existing.getExpiresAt().isBefore(Instant.now())) {
            // Replay protection: revoke all tokens for user if a revoked token is reused
            if (existing.isRevoked()) {
                refreshTokenRepository.deleteByUserId(existing.getUserId());
            }
            throw new BusinessException("Refresh token expired or revoked");
        }

        User user = userRepository.findById(existing.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!"ACTIVE".equalsIgnoreCase(user.getStatus())) {
            throw new ForbiddenException("User account is not active");
        }

        String rawNewRefresh = UUID.randomUUID() + "." + UUID.randomUUID();
        String newHash = sha256(rawNewRefresh);

        existing.setRevoked(true);
        existing.setReplacedByHash(newHash);
        refreshTokenRepository.save(existing);

        saveRefreshToken(user.getId(), newHash);
        UserPrincipal principal = toPrincipal(user);
        Patient patient = patientRepository.findByUserId(user.getId()).orElse(null);

        return new AuthDtos.AuthResponse(
                jwtService.generateAccessToken(principal),
                rawNewRefresh,
                toUserProfileDto(user, principal, patient)
        );
    }

    @Transactional
    public void logout(UUID userId, String refreshToken) {
        if (refreshToken != null && !refreshToken.isBlank()) {
            refreshTokenRepository.findByTokenHash(sha256(refreshToken)).ifPresent(rt -> {
                rt.setRevoked(true);
                refreshTokenRepository.save(rt);
            });
        } else {
            refreshTokenRepository.deleteByUserId(userId);
        }
    }

    @Transactional
    public AuthDtos.AuthResponse registerPatient(AuthDtos.PatientRegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        String mobile = patientIdentityHelper.normalizePhone(request.mobileNumber());
        String identityHash = patientIdentityHelper.computeIdentityHash(request.fullName(), request.dateOfBirth(), mobile);

        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("An account with this email already exists. Please sign in to use your existing Global Patient ID.");
        }
        if (patientRepository.findByIdentityHash(identityHash).isPresent()) {
            throw new ConflictException("A patient profile matching this identity already exists. Duplicate Global Patient profiles are prevented.");
        }
        if (patientRepository.findByMobileNumber(mobile).isPresent()) {
            throw new ConflictException("A patient profile with this mobile number already exists. Please sign in or request account merge.");
        }

        Role patientRole = roleRepository.findByCode("PATIENT")
                .orElseThrow(() -> new IllegalStateException("PATIENT role missing"));

        User user = new User();
        user.setEmail(email);
        user.setFullName(request.fullName().trim());
        user.setPhone(mobile);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setStatus("ACTIVE");
        user.setRoles(Set.of(patientRole));
        user = userRepository.save(user);

        Patient patient = new Patient();
        patient.setUserId(user.getId());
        patient.setGlobalPatientId(patientIdentityHelper.nextGlobalPatientId());
        patient.setFullName(request.fullName().trim());
        patient.setEmail(email);
        patient.setMobileNumber(mobile);
        patient.setDateOfBirth(request.dateOfBirth());
        patient.setGender(request.gender().trim().toUpperCase());
        patient.setAddress(request.address());
        patient.setEmergencyContact(request.emergencyContact());
        patient.setBloodGroup(request.bloodGroup());
        patient.setAllergies(request.allergies());
        patient.setIdentityHash(identityHash);
        patient = patientRepository.save(patient);

        auditService.logExplicitActor(null, user.getId(), user.getEmail(), "PATIENT",
                "PATIENT_REGISTERED", "PATIENT", patient.getGlobalPatientId(), "SUCCESS",
                "Global patient registered with ID " + patient.getGlobalPatientId(), null);

        return issueTokensForUser(user, patient);
    }

    @Transactional
    public String requestPasswordReset(String email) {
        User user = userRepository.findByEmailIgnoreCase(email.trim()).orElse(null);
        if (user == null) {
            return "If an account exists, password reset instructions have been prepared.";
        }
        String token = UUID.randomUUID().toString();
        user.setPasswordResetToken(sha256(token));
        user.setPasswordResetExpiresAt(Instant.now().plus(30, ChronoUnit.MINUTES));
        userRepository.save(user);
        auditService.logExplicitActor(user.getHospitalId(), user.getId(), user.getEmail(), "",
                "PASSWORD_RESET_REQUEST", "USER", user.getId().toString(), "SUCCESS", "Reset token generated", null);
        return token;
    }

    @Transactional
    public void confirmPasswordReset(AuthDtos.PasswordResetConfirmRequest request) {
        User user = userRepository.findByPasswordResetToken(sha256(request.token()))
                .orElseThrow(() -> new BusinessException("Invalid or expired password reset token"));
        if (user.getPasswordResetExpiresAt() == null || user.getPasswordResetExpiresAt().isBefore(Instant.now())) {
            throw new BusinessException("Password reset token has expired");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setPasswordResetToken(null);
        user.setPasswordResetExpiresAt(null);
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        userRepository.save(user);
        refreshTokenRepository.deleteByUserId(user.getId());
    }

    @Transactional(readOnly = true)
    public AuthDtos.UserProfileDto getCurrentProfile(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        UserPrincipal principal = toPrincipal(user);
        Patient patient = patientRepository.findByUserId(user.getId()).orElse(null);
        return toUserProfileDto(user, principal, patient);
    }

    @Transactional
    public void updateFcmToken(UUID userId, String fcmToken) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        user.setFcmToken(fcmToken);
        userRepository.save(user);
    }

    public UserPrincipal toPrincipal(User user) {
        Set<String> roleCodes = user.getRoles().stream().map(Role::getCode).collect(Collectors.toSet());
        Set<String> permissionCodes = user.getRoles().stream()
                .flatMap(r -> r.getPermissions().stream())
                .map(Permission::getCode)
                .collect(Collectors.toSet());
        UUID patientId = patientRepository.findByUserId(user.getId()).map(Patient::getId).orElse(null);

        return new UserPrincipal(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getPasswordHash(),
                user.getHospitalId(),
                patientId,
                "ACTIVE".equalsIgnoreCase(user.getStatus()),
                roleCodes,
                permissionCodes
        );
    }

    private AuthDtos.AuthResponse issueTokensForUser(User user) {
        Patient patient = patientRepository.findByUserId(user.getId()).orElse(null);
        return issueTokensForUser(user, patient);
    }

    private AuthDtos.AuthResponse issueTokensForUser(User user, Patient patient) {
        UserPrincipal principal = toPrincipal(user);
        String accessToken = jwtService.generateAccessToken(principal);
        String rawRefreshToken = UUID.randomUUID() + "." + UUID.randomUUID();
        saveRefreshToken(user.getId(), sha256(rawRefreshToken));
        return new AuthDtos.AuthResponse(accessToken, rawRefreshToken, toUserProfileDto(user, principal, patient));
    }

    private void saveRefreshToken(UUID userId, String tokenHash) {
        RefreshToken rt = new RefreshToken();
        rt.setUserId(userId);
        rt.setTokenHash(tokenHash);
        rt.setExpiresAt(Instant.now().plusMillis(appProperties.jwt().refreshTokenExpirationMs()));
        refreshTokenRepository.save(rt);
    }

    private AuthDtos.UserProfileDto toUserProfileDto(User user, UserPrincipal principal, Patient patient) {
        return new AuthDtos.UserProfileDto(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getPhone(),
                user.getHospitalId(),
                patient != null ? patient.getId() : null,
                patient != null ? patient.getGlobalPatientId() : null,
                user.getStatus(),
                principal.getRoles(),
                principal.getPermissions()
        );
    }

    private void recordLoginAttempt(String email, String ipAddress, boolean success, String reason) {
        LoginAttempt attempt = new LoginAttempt();
        attempt.setEmail(email);
        attempt.setIpAddress(ipAddress);
        attempt.setSuccess(success);
        attempt.setFailureReason(reason);
        loginAttemptRepository.save(attempt);
    }

    private String sha256(String value) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
