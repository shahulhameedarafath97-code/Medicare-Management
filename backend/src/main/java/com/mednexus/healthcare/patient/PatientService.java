package com.mednexus.healthcare.patient;

import com.mednexus.healthcare.auth.*;
import com.mednexus.healthcare.common.*;
import com.mednexus.healthcare.hospital.Hospital;
import com.mednexus.healthcare.hospital.HospitalRepository;
import com.mednexus.healthcare.platform.AuditService;
import com.mednexus.healthcare.security.TenantAccessService;
import com.mednexus.healthcare.security.UserPrincipal;
import jakarta.validation.constraints.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

@Service
public class PatientService {

    public record UpdatePatientContactRequest(
            @NotBlank @Size(min = 8, max = 32) String mobileNumber,
            String address,
            String emergencyContact,
            String bloodGroup,
            String allergies,
            String chronicConditions
    ) {}

    public record ReceptionRegisterPatientRequest(
            String existingGlobalPatientId,
            String fullName,
            @Email String email,
            String mobileNumber,
            LocalDate dateOfBirth,
            String gender,
            String address,
            String emergencyContact,
            String bloodGroup,
            String allergies,
            String temporaryPassword
    ) {}

    public record ConsentRequest(
            @NotNull UUID targetHospitalId,
            boolean shareMedicalHistory,
            boolean sharePrescriptions,
            boolean shareLabReports,
            boolean shareScanReports
    ) {}

    private final PatientRepository patientRepository;
    private final HospitalPatientRepository hospitalPatientRepository;
    private final PatientConsentRepository consentRepository;
    private final HospitalRepository hospitalRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PatientIdentityHelper identityHelper;
    private final PasswordEncoder passwordEncoder;
    private final TenantAccessService tenantAccessService;
    private final AuditService auditService;

    public PatientService(
            PatientRepository patientRepository,
            HospitalPatientRepository hospitalPatientRepository,
            PatientConsentRepository consentRepository,
            HospitalRepository hospitalRepository,
            UserRepository userRepository,
            RoleRepository roleRepository,
            PatientIdentityHelper identityHelper,
            PasswordEncoder passwordEncoder,
            TenantAccessService tenantAccessService,
            AuditService auditService
    ) {
        this.patientRepository = patientRepository;
        this.hospitalPatientRepository = hospitalPatientRepository;
        this.consentRepository = consentRepository;
        this.hospitalRepository = hospitalRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.identityHelper = identityHelper;
        this.passwordEncoder = passwordEncoder;
        this.tenantAccessService = tenantAccessService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public Patient getMyProfile(UserPrincipal principal) {
        return patientRepository.findByUserId(principal.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Patient profile not found"));
    }

    @Transactional
    public Patient updateMyContactInfo(UserPrincipal principal, UpdatePatientContactRequest req) {
        Patient p = getMyProfile(principal);
        UUID currentPatientId = p.getId();
        String mobile = identityHelper.normalizePhone(req.mobileNumber());
        patientRepository.findByMobileNumber(mobile).ifPresent(other -> {
            if (!other.getId().equals(currentPatientId)) {
                throw new ConflictException("Mobile number already belongs to another patient profile");
            }
        });
        p.setMobileNumber(mobile);
        p.setAddress(req.address());
        p.setEmergencyContact(req.emergencyContact());
        if (req.bloodGroup() != null) p.setBloodGroup(req.bloodGroup());
        if (req.allergies() != null) p.setAllergies(req.allergies());
        if (req.chronicConditions() != null) p.setChronicConditions(req.chronicConditions());
        p = patientRepository.save(p);

        userRepository.findById(principal.getUserId()).ifPresent(u -> {
            u.setPhone(mobile);
            userRepository.save(u);
        });
        return p;
    }

    @Transactional
    public Map<String, Object> registerOrLinkHospitalPatient(ReceptionRegisterPatientRequest req) {
        UUID hospitalId = tenantAccessService.requireCurrentHospitalId();
        Patient patient = null;

        if (req.existingGlobalPatientId() != null && !req.existingGlobalPatientId().isBlank()) {
            patient = patientRepository.findByGlobalPatientId(req.existingGlobalPatientId().trim().toUpperCase())
                    .orElseThrow(() -> new ResourceNotFoundException("Global Patient ID not found: " + req.existingGlobalPatientId()));
        } else if (req.mobileNumber() != null && !req.mobileNumber().isBlank()) {
            String normalizedMobile = identityHelper.normalizePhone(req.mobileNumber());
            patient = patientRepository.findByMobileNumber(normalizedMobile).orElse(null);
        }

        if (patient == null && req.email() != null && !req.email().isBlank()) {
            patient = patientRepository.findByEmailIgnoreCase(req.email().trim()).orElse(null);
        }

        if (patient == null) {
            if (req.fullName() == null || req.email() == null || req.mobileNumber() == null || req.dateOfBirth() == null || req.gender() == null) {
                throw new BusinessException("Full name, email, mobile number, date of birth, and gender are required for new patient registration");
            }
            String email = req.email().trim().toLowerCase();
            String mobile = identityHelper.normalizePhone(req.mobileNumber());
            String identityHash = identityHelper.computeIdentityHash(req.fullName(), req.dateOfBirth(), mobile);
            if (patientRepository.findByIdentityHash(identityHash).isPresent()) {
                throw new ConflictException("Duplicate patient identity detected. Link using existing Global Patient ID.");
            }
            if (userRepository.existsByEmailIgnoreCase(email)) {
                throw new ConflictException("Email already registered in system");
            }

            Role patientRole = roleRepository.findByCode("PATIENT")
                    .orElseThrow(() -> new IllegalStateException("PATIENT role missing"));

            User user = new User();
            user.setEmail(email);
            user.setFullName(req.fullName().trim());
            user.setPhone(mobile);
            String pwd = (req.temporaryPassword() != null && req.temporaryPassword().length() >= 8)
                    ? req.temporaryPassword()
                    : UUID.randomUUID().toString();
            user.setPasswordHash(passwordEncoder.encode(pwd));
            user.setStatus("ACTIVE");
            user.setRoles(Set.of(patientRole));
            user = userRepository.save(user);

            patient = new Patient();
            patient.setUserId(user.getId());
            patient.setGlobalPatientId(identityHelper.nextGlobalPatientId());
            patient.setFullName(req.fullName().trim());
            patient.setEmail(email);
            patient.setMobileNumber(mobile);
            patient.setDateOfBirth(req.dateOfBirth());
            patient.setGender(req.gender().trim().toUpperCase());
            patient.setAddress(req.address());
            patient.setEmergencyContact(req.emergencyContact());
            patient.setBloodGroup(req.bloodGroup());
            patient.setAllergies(req.allergies());
            patient.setIdentityHash(identityHash);
            patient = patientRepository.save(patient);
        }

        HospitalPatient hp = ensureHospitalPatientLink(hospitalId, patient.getId(), "RECEPTION");
        auditService.log(hospitalId, "HOSPITAL_PATIENT_LINKED", "PATIENT", patient.getGlobalPatientId(), "SUCCESS",
                "Patient linked to hospital MRN " + hp.getHospitalMrn());

        return Map.of("patient", patient, "hospitalRegistration", hp);
    }

    @Transactional
    public HospitalPatient ensureHospitalPatientLink(UUID hospitalId, UUID patientId, String channel) {
        return hospitalPatientRepository.findByHospitalIdAndPatientId(hospitalId, patientId)
                .map(existing -> {
                    existing.setLastVisitAt(Instant.now());
                    return hospitalPatientRepository.save(existing);
                })
                .orElseGet(() -> {
                    HospitalPatient hp = new HospitalPatient();
                    hp.setHospitalId(hospitalId);
                    hp.setPatientId(patientId);
                    hp.setHospitalMrn(CodeGenerator.nextCode("MRN"));
                    hp.setRegisteredVia(channel);
                    return hospitalPatientRepository.save(hp);
                });
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listHospitalPatients(String query) {
        UUID hospitalId = tenantAccessService.requireCurrentHospitalId();
        List<HospitalPatient> links = hospitalPatientRepository.findByHospitalIdOrderByLastVisitAtDesc(hospitalId);
        List<Map<String, Object>> result = new ArrayList<>();
        for (HospitalPatient link : links) {
            Patient p = patientRepository.findById(link.getPatientId()).orElse(null);
            if (p == null) continue;
            if (query != null && !query.isBlank()) {
                String q = query.trim().toLowerCase();
                if (!p.getFullName().toLowerCase().contains(q)
                        && !p.getGlobalPatientId().toLowerCase().contains(q)
                        && !p.getMobileNumber().contains(q)
                        && !link.getHospitalMrn().toLowerCase().contains(q)) {
                    continue;
                }
            }
            result.add(Map.of("patient", p, "hospitalRegistration", link));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public Patient lookupGlobalPatientForHospital(String query) {
        tenantAccessService.requireCurrentHospitalId();
        String q = query.trim();
        return patientRepository.findByGlobalPatientId(q.toUpperCase())
                .or(() -> patientRepository.findByMobileNumber(identityHelper.normalizePhone(q)))
                .or(() -> patientRepository.findByEmailIgnoreCase(q))
                .orElseThrow(() -> new ResourceNotFoundException("No global patient found matching: " + query));
    }

    @Transactional
    public PatientConsent grantOrUpdateConsent(UserPrincipal principal, ConsentRequest req) {
        Patient patient = getMyProfile(principal);
        hospitalRepository.findById(req.targetHospitalId())
                .orElseThrow(() -> new ResourceNotFoundException("Target hospital not found"));

        PatientConsent consent = consentRepository
                .findFirstByPatientIdAndTargetHospitalIdAndStatusOrderByGrantedAtDesc(
                        patient.getId(), req.targetHospitalId(), "GRANTED")
                .orElseGet(PatientConsent::new);

        consent.setPatientId(patient.getId());
        consent.setTargetHospitalId(req.targetHospitalId());
        consent.setShareMedicalHistory(req.shareMedicalHistory());
        consent.setSharePrescriptions(req.sharePrescriptions());
        consent.setShareLabReports(req.shareLabReports());
        consent.setShareScanReports(req.shareScanReports());
        consent.setStatus("GRANTED");
        consent.setRevokedAt(null);
        consent = consentRepository.save(consent);

        auditService.log(req.targetHospitalId(), "CONSENT_GRANTED", "PATIENT_CONSENT", consent.getId().toString(),
                "SUCCESS", "Patient " + patient.getGlobalPatientId() + " updated record sharing consent");
        return consent;
    }

    @Transactional
    public PatientConsent revokeConsent(UserPrincipal principal, UUID consentId) {
        Patient patient = getMyProfile(principal);
        PatientConsent consent = consentRepository.findById(consentId)
                .orElseThrow(() -> new ResourceNotFoundException("Consent record not found"));
        if (!consent.getPatientId().equals(patient.getId())) {
            throw new ForbiddenException("Cannot modify another patient's consent");
        }
        consent.setStatus("REVOKED");
        consent.setRevokedAt(Instant.now());
        consent = consentRepository.save(consent);
        auditService.log(consent.getTargetHospitalId(), "CONSENT_REVOKED", "PATIENT_CONSENT", consent.getId().toString(),
                "SUCCESS", "Patient revoked cross-hospital sharing");
        return consent;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listMyConsents(UserPrincipal principal) {
        Patient patient = getMyProfile(principal);
        return consentRepository.findByPatientIdOrderByGrantedAtDesc(patient.getId()).stream()
                .map(c -> {
                    String hospName = hospitalRepository.findById(c.getTargetHospitalId())
                            .map(Hospital::getName).orElse("Hospital");
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("consent", c);
                    m.put("targetHospitalName", hospName);
                    return m;
                }).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listMyRegisteredHospitals(UserPrincipal principal) {
        Patient patient = getMyProfile(principal);
        return hospitalPatientRepository.findByPatientIdOrderByLastVisitAtDesc(patient.getId()).stream()
                .map(hp -> {
                    Hospital h = hospitalRepository.findById(hp.getHospitalId()).orElse(null);
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("registration", hp);
                    m.put("hospital", h);
                    return m;
                }).toList();
    }
}
