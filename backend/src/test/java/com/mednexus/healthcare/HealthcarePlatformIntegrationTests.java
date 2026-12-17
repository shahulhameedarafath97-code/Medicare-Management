package com.mednexus.healthcare;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mednexus.healthcare.auth.*;
import com.mednexus.healthcare.patient.PatientRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class HealthcarePlatformIntegrationTests {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserRepository userRepository;
    @Autowired RoleRepository roleRepository;
    @Autowired PatientRepository patientRepository;
    @Autowired PasswordEncoder passwordEncoder;

    private String superAdminToken;

    @BeforeEach
    void setupSuperAdmin() throws Exception {
        if (userRepository.findByEmailIgnoreCase("super@test.local").isEmpty()) {
            Role role = roleRepository.findByCode("SUPER_ADMIN").orElseThrow();
            User u = new User();
            u.setEmail("super@test.local");
            u.setFullName("Platform Owner");
            u.setPasswordHash(passwordEncoder.encode("StrongPass123!"));
            u.setStatus("ACTIVE");
            u.setRoles(Set.of(role));
            userRepository.save(u);
        }
        superAdminToken = loginAndGetAccessToken("super@test.local", "StrongPass123!");
    }

    @Test
    void fullMultiTenantPlatformLifecycleAndSecurityVerification() throws Exception {
        // 1. Create Hospital A & Hospital B and assign Hospital Admins
        String hospAId = createHospital("Apex General Hospital", "Bengaluru", "REG-A1");
        String hospBId = createHospital("Metro Specialty Hospital", "Chennai", "REG-B1");

        assignHospitalAdmin(hospAId, "Admin A", "admina@test.local", "PassWord123!");
        assignHospitalAdmin(hospBId, "Admin B", "adminb@test.local", "PassWord123!");

        String adminAToken = loginAndGetAccessToken("admina@test.local", "PassWord123!");
        String adminBToken = loginAndGetAccessToken("adminb@test.local", "PassWord123!");

        // 2. Hospital Admin A configures department, doctor (limit=5), receptionist, lab & scan staff & catalogs
        String deptAId = createDepartment(adminAToken, "CARD", "Cardiology");
        String docAId = createDoctor(adminAToken, deptAId, "Dr. Asha Rao", "asha@test.local", "PassWord123!", 5);
        createStaff(adminAToken, "Rec A", "reca@test.local", "PassWord123!", "RECEPTIONIST");
        createStaff(adminAToken, "Lab Tech A", "laba@test.local", "PassWord123!", "LAB_ADMIN");
        createStaff(adminAToken, "Rad Tech A", "rada@test.local", "PassWord123!", "RADIOLOGY_ADMIN");

        String recAToken = loginAndGetAccessToken("reca@test.local", "PassWord123!");
        String docAToken = loginAndGetAccessToken("asha@test.local", "PassWord123!");
        String labAToken = loginAndGetAccessToken("laba@test.local", "PassWord123!");
        String radAToken = loginAndGetAccessToken("rada@test.local", "PassWord123!");

        // Hospital Admin CANNOT assign SUPER_ADMIN role
        mockMvc.perform(post("/api/v1/hospital/staff")
                        .header("Authorization", "Bearer " + adminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Rogue","email":"rogue@test.local","password":"PassWord123!","roleCode":"SUPER_ADMIN"}
                                """))
                .andExpect(status().isForbidden());

        // Receptionist CANNOT create prescriptions
        mockMvc.perform(post("/api/v1/hospital/prescriptions")
                        .header("Authorization", "Bearer " + recAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"consultationId":"%s","diagnosis":"Test","items":[{"medicineName":"Med","dosage":"1","frequency":"OD","duration":"5d"}]}
                                """.formatted(UUID.randomUUID())))
                .andExpect(status().isForbidden());

        // 3. Tenant Isolation: Hospital Admin B cannot modify Hospital A's department
        mockMvc.perform(patch("/api/v1/hospital/departments/" + deptAId + "/active?active=false")
                        .header("Authorization", "Bearer " + adminBToken))
                .andExpect(status().isForbidden());

        // 4. Patient Registration + Global Patient ID + Duplicate Prevention
        MvcResult regRes = mockMvc.perform(post("/api/v1/auth/patient/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName":"Riya Patel",
                                  "email":"riya@test.local",
                                  "mobileNumber":"+919876543210",
                                  "dateOfBirth":"1995-03-20",
                                  "gender":"FEMALE",
                                  "address":"Indiranagar",
                                  "emergencyContact":"+919876500000",
                                  "allergies":"Sulfa drugs",
                                  "password":"PatientPass123!"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode regJson = objectMapper.readTree(regRes.getResponse().getContentAsString()).path("data");
        String patientToken = regJson.path("accessToken").asText();
        String refreshToken = regJson.path("refreshToken").asText();
        String patientId = regJson.path("user").path("patientId").asText();
        String globalPatientId = regJson.path("user").path("globalPatientId").asText();
        assertThat(globalPatientId).startsWith("PAT-9");

        // Duplicate registration with same identity/mobile/email must fail with 409
        mockMvc.perform(post("/api/v1/auth/patient/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName":"Riya Patel",
                                  "email":"riya2@test.local",
                                  "mobileNumber":"+919876543210",
                                  "dateOfBirth":"1995-03-20",
                                  "gender":"FEMALE",
                                  "password":"PatientPass123!"
                                }
                                """))
                .andExpect(status().isConflict());

        // Refresh Token Rotation check: rotate once, then reuse of old refresh token must fail
        MvcResult refRes = mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refreshToken + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String rotatedAccess = objectMapper.readTree(refRes.getResponse().getContentAsString()).path("data").path("accessToken").asText();
        assertThat(rotatedAccess).isNotBlank();

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refreshToken + "\"}"))
                .andExpect(status().isBadRequest());

        // 5. Concurrent Shared Token Booking (Reception + Patient simultaneously) & Limit Enforcement
        // Register 4 additional patients for concurrent token contention
        List<String> concurrentPatientTokens = new ArrayList<>();
        concurrentPatientTokens.add(patientToken);
        for (int i = 1; i <= 4; i++) {
            String pTok = registerQuickPatient("Test Pat " + i, "pat" + i + "@test.local", "+91900000000" + i);
            concurrentPatientTokens.add(pTok);
        }

        LocalDate today = LocalDate.now();
        ExecutorService pool = Executors.newFixedThreadPool(5);
        List<Future<Integer>> futures = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            final int idx = i;
            futures.add(pool.submit(() -> {
                String tok = (idx % 2 == 0) ? concurrentPatientTokens.get(idx) : recAToken;
                String body = (idx % 2 == 0)
                        ? """
                          {"hospitalId":"%s","targetType":"DOCTOR_CONSULTATION","targetId":"%s","appointmentDate":"%s","bookingChannel":"MOBILE_APP"}
                          """.formatted(hospAId, docAId, today)
                        : """
                          {"globalPatientId":"%s","targetType":"DOCTOR_CONSULTATION","targetId":"%s","appointmentDate":"%s","bookingChannel":"RECEPTION_WALK_IN"}
                          """.formatted(
                                patientRepository.findByEmailIgnoreCase(idx == 1 ? "pat1@test.local" : "pat3@test.local").orElseThrow().getGlobalPatientId(),
                                docAId, today);
                MvcResult r = mockMvc.perform(post("/api/v1/tokens/book")
                                .header("Authorization", "Bearer " + tok)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                        .andExpect(status().isOk())
                        .andReturn();
                return objectMapper.readTree(r.getResponse().getContentAsString())
                        .path("data").path("token").path("tokenNumber").asInt();
            }));
        }
        Set<Integer> bookedNumbers = new HashSet<>();
        for (Future<Integer> f : futures) {
            bookedNumbers.add(f.get(10, TimeUnit.SECONDS));
        }
        pool.shutdown();
        assertThat(bookedNumbers).containsExactlyInAnyOrder(1, 2, 3, 4, 5);

        // 6th booking must fail because doctor's daily limit is 5
        String sixthTok = registerQuickPatient("Sixth Pat", "sixth@test.local", "+919000000099");
        mockMvc.perform(post("/api/v1/tokens/book")
                        .header("Authorization", "Bearer " + sixthTok)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"hospitalId":"%s","targetType":"DOCTOR_CONSULTATION","targetId":"%s","appointmentDate":"%s"}
                                """.formatted(hospAId, docAId, today)))
                .andExpect(status().isConflict());

        // 6. Consultation, Prescription, PDF Generation & Immutability
        MvcResult conRes = mockMvc.perform(post("/api/v1/hospital/consultations")
                        .header("Authorization", "Bearer " + docAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"patientId":"%s","symptoms":"Mild chest discomfort","diagnosis":"Gastritis","clinicalNotes":"Advised antacids","completeConsultation":true}
                                """.formatted(patientId)))
                .andExpect(status().isOk())
                .andReturn();
        String consultationId = objectMapper.readTree(conRes.getResponse().getContentAsString()).path("data").path("id").asText();

        MvcResult rxRes = mockMvc.perform(post("/api/v1/hospital/prescriptions")
                        .header("Authorization", "Bearer " + docAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"consultationId":"%s","diagnosis":"Gastritis","instructions":"Take before meals","items":[{"medicineName":"Pantoprazole 40mg","dosage":"40mg","frequency":"OD","duration":"14 days"}]}
                                """.formatted(consultationId)))
                .andExpect(status().isOk())
                .andReturn();
        String rxId = objectMapper.readTree(rxRes.getResponse().getContentAsString()).path("data").path("id").asText();

        // Immutability check
        mockMvc.perform(put("/api/v1/hospital/prescriptions/" + rxId)
                        .header("Authorization", "Bearer " + docAToken))
                .andExpect(status().isConflict());

        // Prescription PDF download check
        mockMvc.perform(get("/api/v1/prescriptions/" + rxId + "/pdf")
                        .header("Authorization", "Bearer " + patientToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF));

        // 7. Lab Order -> Sample -> Report -> Publish -> PDF
        String labTestId = createLabTest(labAToken, "CBC", "Complete Blood Count");
        MvcResult loRes = mockMvc.perform(post("/api/v1/hospital/lab/orders")
                        .header("Authorization", "Bearer " + docAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"patientId":"%s","consultationId":"%s","labTestIds":["%s"]}
                                """.formatted(patientId, consultationId, labTestId)))
                .andExpect(status().isOk())
                .andReturn();
        String labOrderId = objectMapper.readTree(loRes.getResponse().getContentAsString()).path("data").path("id").asText();

        mockMvc.perform(post("/api/v1/hospital/lab/orders/" + labOrderId + "/collect-sample")
                        .header("Authorization", "Bearer " + labAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sampleType\":\"Whole Blood\"}"))
                .andExpect(status().isOk());

        MvcResult lrRes = mockMvc.perform(post("/api/v1/hospital/lab/orders/" + labOrderId + "/report")
                        .header("Authorization", "Bearer " + labAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"testName":"Complete Blood Count","remarks":"Normal","results":[{"parameterName":"Hemoglobin","resultValue":"13.8","unit":"g/dL","referenceRange":"12.0-15.5","flag":"NORMAL"}]}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        String labReportId = objectMapper.readTree(lrRes.getResponse().getContentAsString()).path("data").path("id").asText();

        // Draft lab report must be forbidden for patient before verification
        mockMvc.perform(get("/api/v1/lab/reports/" + labReportId + "/pdf")
                        .header("Authorization", "Bearer " + patientToken))
                .andExpect(status().isForbidden());

        // Publish & verify patient access + PDF
        mockMvc.perform(post("/api/v1/hospital/lab/reports/" + labReportId + "/publish")
                        .header("Authorization", "Bearer " + labAToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/lab/reports/" + labReportId + "/pdf")
                        .header("Authorization", "Bearer " + patientToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF));

        // 8. Scan Order -> Report -> Publish -> PDF
        String scanSvcId = createScanService(radAToken, "XRAY1", "Chest X-Ray", "X-Ray");
        MvcResult soRes = mockMvc.perform(post("/api/v1/hospital/scan/orders")
                        .header("Authorization", "Bearer " + docAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"patientId":"%s","scanServiceId":"%s","clinicalIndication":"Routine check"}
                                """.formatted(patientId, scanSvcId)))
                .andExpect(status().isOk())
                .andReturn();
        String scanOrderId = objectMapper.readTree(soRes.getResponse().getContentAsString()).path("data").path("id").asText();

        MvcResult srRes = mockMvc.perform(post("/api/v1/hospital/scan/orders/" + scanOrderId + "/report-json")
                        .header("Authorization", "Bearer " + radAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"findings\":\"Clear lung fields\",\"impression\":\"Normal chest radiograph\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String scanReportId = objectMapper.readTree(srRes.getResponse().getContentAsString()).path("data").path("id").asText();

        mockMvc.perform(post("/api/v1/hospital/scan/reports/" + scanReportId + "/publish")
                        .header("Authorization", "Bearer " + radAToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/scan/reports/" + scanReportId + "/pdf")
                        .header("Authorization", "Bearer " + patientToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF));

        // 9. Cross-Hospital Record Sharing & Consent Isolation
        // Hospital B must see ZERO records from Hospital A initially
        MvcResult beforeConsent = mockMvc.perform(get("/api/v1/hospital/patients/" + patientId + "/records")
                        .header("Authorization", "Bearer " + adminBToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode beforeNode = objectMapper.readTree(beforeConsent.getResponse().getContentAsString()).path("data");
        assertThat(beforeNode.path("crossHospitalConsentActive").asBoolean()).isFalse();
        assertThat(beforeNode.path("prescriptions")).isEmpty();
        assertThat(beforeNode.path("labReports")).isEmpty();

        // Patient grants consent to Hospital B
        MvcResult consentRes = mockMvc.perform(post("/api/v1/patient/consents")
                        .header("Authorization", "Bearer " + patientToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"targetHospitalId":"%s","shareMedicalHistory":true,"sharePrescriptions":true,"shareLabReports":true,"shareScanReports":true}
                                """.formatted(hospBId)))
                .andExpect(status().isOk())
                .andReturn();
        String consentId = objectMapper.readTree(consentRes.getResponse().getContentAsString()).path("data").path("id").asText();

        // Now Hospital B can view authorized records
        MvcResult afterConsent = mockMvc.perform(get("/api/v1/hospital/patients/" + patientId + "/records")
                        .header("Authorization", "Bearer " + adminBToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode afterNode = objectMapper.readTree(afterConsent.getResponse().getContentAsString()).path("data");
        assertThat(afterNode.path("crossHospitalConsentActive").asBoolean()).isTrue();
        assertThat(afterNode.path("prescriptions")).hasSize(1);
        assertThat(afterNode.path("labReports")).hasSize(1);
        assertThat(afterNode.path("scanReports")).hasSize(1);

        // Patient revokes consent -> Hospital B is blocked from reading Hospital A records again
        mockMvc.perform(post("/api/v1/patient/consents/" + consentId + "/revoke")
                        .header("Authorization", "Bearer " + patientToken))
                .andExpect(status().isOk());
        MvcResult afterRevoke = mockMvc.perform(get("/api/v1/hospital/patients/" + patientId + "/records")
                        .header("Authorization", "Bearer " + adminBToken))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(objectMapper.readTree(afterRevoke.getResponse().getContentAsString())
                .path("data").path("prescriptions")).isEmpty();

        // 10. AI Permission Enforcement & Emergency Triage Guard
        mockMvc.perform(post("/api/v1/ai/super-admin")
                        .header("Authorization", "Bearer " + patientToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"prompt\":\"Show all hospitals\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/ai/hospital-admin")
                        .header("Authorization", "Bearer " + adminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"prompt\":\"Summarize today's queue\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.assistantRole").value("HOSPITAL_ADMIN_AI"));

        mockMvc.perform(post("/api/v1/ai/doctor")
                        .header("Authorization", "Bearer " + docAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"prompt":"Draft SOAP note","patientId":"%s"}
                                """.formatted(patientId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.requiresDoctorApproval").value(true));

        mockMvc.perform(post("/api/v1/ai/patient")
                        .header("Authorization", "Bearer " + patientToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"prompt\":\"I have severe chest pain and shortness of breath\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.emergencyAlert").value(true));
    }

    private String loginAndGetAccessToken(String email, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("accessToken").asText();
    }

    private String createHospital(String name, String city, String regNo) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/super-admin/hospitals")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"%s","hospitalType":"Multispecialty","address":"Main Road","city":"%s","state":"KA","country":"India","phone":"+918000000000","email":"%s@hosp.local","registrationNumber":"%s"}
                                """.formatted(name, city, regNo.toLowerCase(), regNo)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("id").asText();
    }

    private void assignHospitalAdmin(String hospitalId, String fullName, String email, String password) throws Exception {
        mockMvc.perform(post("/api/v1/super-admin/hospitals/" + hospitalId + "/admins")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"%s","email":"%s","password":"%s"}
                                """.formatted(fullName, email, password)))
                .andExpect(status().isOk());
    }

    private String createDepartment(String token, String code, String name) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/hospital/departments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"%s","name":"%s","description":"Dept"}
                                """.formatted(code, name)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("id").asText();
    }

    private String createDoctor(String token, String deptId, String fullName, String email, String password, int limit) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/hospital/doctors")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"%s","email":"%s","password":"%s","departmentId":"%s","qualification":"MD","specialization":"Cardiology","experienceYears":10,"dailyTokenLimit":%d,"consultationFee":500}
                                """.formatted(fullName, email, password, deptId, limit)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("id").asText();
    }

    private void createStaff(String token, String fullName, String email, String password, String roleCode) throws Exception {
        mockMvc.perform(post("/api/v1/hospital/staff")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"%s","email":"%s","password":"%s","roleCode":"%s"}
                                """.formatted(fullName, email, password, roleCode)))
                .andExpect(status().isOk());
    }

    private String registerQuickPatient(String name, String email, String mobile) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/auth/patient/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"%s","email":"%s","mobileNumber":"%s","dateOfBirth":"1990-01-01","gender":"MALE","password":"PatientPass123!"}
                                """.formatted(name, email, mobile)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("accessToken").asText();
    }

    private String createLabTest(String token, String code, String name) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/hospital/lab/tests")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"testCode":"%s","name":"%s","sampleType":"Blood","price":300,"turnaroundHours":6}
                                """.formatted(code, name)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("id").asText();
    }

    private String createScanService(String token, String code, String name, String modality) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/hospital/scan/services")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"serviceCode":"%s","name":"%s","modality":"%s","price":700}
                                """.formatted(code, name, modality)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("id").asText();
    }
}
