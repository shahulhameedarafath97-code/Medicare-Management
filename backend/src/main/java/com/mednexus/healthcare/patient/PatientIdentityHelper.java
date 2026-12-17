package com.mednexus.healthcare.patient;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class PatientIdentityHelper {

    private final PatientRepository patientRepository;
    private final AtomicLong counter = new AtomicLong(900000);

    public PatientIdentityHelper(PatientRepository patientRepository) {
        this.patientRepository = patientRepository;
    }

    public String computeIdentityHash(String fullName, LocalDate dob, String mobileNumber) {
        String normalized = (fullName == null ? "" : fullName.trim().toLowerCase().replaceAll("\\s+", " "))
                + "|" + dob
                + "|" + normalizePhone(mobileNumber);
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(normalized.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public String normalizePhone(String phone) {
        if (phone == null) return "";
        return phone.replaceAll("[^0-9+]", "");
    }

    public synchronized String nextGlobalPatientId() {
        long base = Math.max(counter.get(), 900000 + patientRepository.count());
        String candidate;
        do {
            base++;
            candidate = "PAT-" + base;
        } while (patientRepository.findByGlobalPatientId(candidate).isPresent());
        counter.set(base);
        return candidate;
    }
}
