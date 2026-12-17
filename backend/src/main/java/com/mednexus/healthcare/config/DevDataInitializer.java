package com.mednexus.healthcare.config;

import com.mednexus.healthcare.auth.*;
import com.mednexus.healthcare.hospital.*;
import com.mednexus.healthcare.lab.*;
import com.mednexus.healthcare.patient.*;
import com.mednexus.healthcare.scan.ScanServiceEntity;
import com.mednexus.healthcare.scan.ScanServiceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Set;
import java.util.UUID;

@Component
public class DevDataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DevDataInitializer.class);

    private final AppProperties properties;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final HospitalRepository hospitalRepository;
    private final DepartmentRepository departmentRepository;
    private final DoctorRepository doctorRepository;
    private final NurseRepository nurseRepository;
    private final HospitalStaffRepository staffRepository;
    private final HospitalFacilityRepository facilityRepository;
    private final LabCategoryRepository labCategoryRepository;
    private final LabTestRepository labTestRepository;
    private final ScanServiceRepository scanServiceRepository;
    private final PatientRepository patientRepository;
    private final HospitalPatientRepository hospitalPatientRepository;
    private final PatientIdentityHelper identityHelper;
    private final PasswordEncoder passwordEncoder;

    public DevDataInitializer(
            AppProperties properties,
            UserRepository userRepository,
            RoleRepository roleRepository,
            HospitalRepository hospitalRepository,
            DepartmentRepository departmentRepository,
            DoctorRepository doctorRepository,
            NurseRepository nurseRepository,
            HospitalStaffRepository staffRepository,
            HospitalFacilityRepository facilityRepository,
            LabCategoryRepository labCategoryRepository,
            LabTestRepository labTestRepository,
            ScanServiceRepository scanServiceRepository,
            PatientRepository patientRepository,
            HospitalPatientRepository hospitalPatientRepository,
            PatientIdentityHelper identityHelper,
            PasswordEncoder passwordEncoder
    ) {
        this.properties = properties;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.hospitalRepository = hospitalRepository;
        this.departmentRepository = departmentRepository;
        this.doctorRepository = doctorRepository;
        this.nurseRepository = nurseRepository;
        this.staffRepository = staffRepository;
        this.facilityRepository = facilityRepository;
        this.labCategoryRepository = labCategoryRepository;
        this.labTestRepository = labTestRepository;
        this.scanServiceRepository = scanServiceRepository;
        this.patientRepository = patientRepository;
        this.hospitalPatientRepository = hospitalPatientRepository;
        this.identityHelper = identityHelper;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (!properties.seed().enabled() || userRepository.count() > 0) {
            return;
        }
        String rawPwd = properties.seed().demoPassword();
        if (rawPwd == null || rawPwd.isBlank()) {
            log.warn("SEED_DEMO_DATA is true but DEMO_DEFAULT_PASSWORD is empty; skipping demo seed.");
            return;
        }
        String pwdHash = passwordEncoder.encode(rawPwd);

        // 1. Super Admin
        createUser(null, "superadmin@mednexus.local", "Dr. Arjun Mehta (Platform Owner)", "+919800000001", pwdHash, "SUPER_ADMIN");

        // 2. Hospitals
        Hospital hospA = createHospital("HOSP-1001", "Sunrise Multispecialty Hospital", "Multispecialty",
                "42 MG Road, Indiranagar", "Bengaluru", "Karnataka", "India", "+918040001001",
                "contact@sunrisehospital.local", "KA-REG-2026-001", "24x7 Emergency | OP 08:00 - 20:00", "+918040001911");

        Hospital hospB = createHospital("HOSP-1002", "Metro Heart & Diagnostic Centre", "Specialty",
                "18 Anna Salai, Teynampet", "Chennai", "Tamil Nadu", "India", "+914440002002",
                "contact@metroheart.local", "TN-REG-2026-002", "07:00 - 22:00", "+914440002911");

        // 3. Hospital A Admins, Staff, Departments, Doctors, Facilities
        createUser(hospA.getId(), "admin@sunrise.local", "Priya Nair", "+919800000010", pwdHash, "HOSPITAL_ADMIN");

        Department cardioA = createDepartment(hospA.getId(), "CARD", "Cardiology", "Heart & Vascular Care", "Mon-Sat 09:00-17:00");
        Department neuroA = createDepartment(hospA.getId(), "NEUR", "Neurology", "Brain & Spine Care", "Mon-Fri 10:00-16:00");
        Department genMedA = createDepartment(hospA.getId(), "GMED", "General Medicine", "Primary & Internal Medicine", "Mon-Sat 08:00-20:00");

        User docUserA = createUser(hospA.getId(), "doctor@sunrise.local", "Dr. Kavitha Rao", "+919800000011", pwdHash, "DOCTOR");
        createDoctor(hospA.getId(), docUserA.getId(), cardioA.getId(), "DOC-1001", "Kavitha Rao",
                "MD, DM (Cardiology)", "Interventional Cardiologist", 14, 10, new BigDecimal("800.00"));

        User docUserA2 = createUser(hospA.getId(), "neuro@sunrise.local", "Dr. Vikram Sen", "+919800000012", pwdHash, "DOCTOR");
        createDoctor(hospA.getId(), docUserA2.getId(), neuroA.getId(), "DOC-1002", "Vikram Sen",
                "MD, DM (Neurology)", "Neurologist", 11, 15, new BigDecimal("900.00"));

        User nurseUserA = createUser(hospA.getId(), "nurse@sunrise.local", "Anitha Joseph", "+919800000013", pwdHash, "NURSE");
        createNurse(hospA.getId(), nurseUserA.getId(), genMedA.getId(), "NUR-1001", "Anitha Joseph", "Morning Shift 08:00-16:00");

        User recUserA = createUser(hospA.getId(), "reception@sunrise.local", "Rohan Verma", "+919800000014", pwdHash, "RECEPTIONIST");
        createStaff(hospA.getId(), recUserA.getId(), null, "STF-1001", "RECEPTIONIST");

        User labTechA = createUser(hospA.getId(), "lab@sunrise.local", "Suresh Kumar", "+919800000015", pwdHash, "LAB_ADMIN");
        createStaff(hospA.getId(), labTechA.getId(), null, "STF-1002", "LAB_ADMIN");

        User scanStaffA = createUser(hospA.getId(), "scan@sunrise.local", "Meera Krishnan", "+919800000016", pwdHash, "RADIOLOGY_ADMIN");
        createStaff(hospA.getId(), scanStaffA.getId(), null, "STF-1003", "RADIOLOGY_ADMIN");

        User pharmA = createUser(hospA.getId(), "pharmacy@sunrise.local", "Deepak Joshi", "+919800000017", pwdHash, "PHARMACIST");
        createStaff(hospA.getId(), pharmA.getId(), null, "STF-1004", "PHARMACIST");

        createFacility(hospA.getId(), "FAC-LAB", "Blood & Clinical Laboratory", "LABORATORY", 40, new BigDecimal("350.00"));
        createFacility(hospA.getId(), "FAC-XRAY", "Digital X-Ray & Imaging", "SCAN_CENTRE", 25, new BigDecimal("600.00"));
        createFacility(hospA.getId(), "FAC-PHARM", "In-House Pharmacy Counter", "PHARMACY", 100, BigDecimal.ZERO);

        LabCategory hemaCat = new LabCategory();
        hemaCat.setHospitalId(hospA.getId());
        hemaCat.setName("Hematology");
        hemaCat.setDescription("Blood cell and coagulation studies");
        hemaCat = labCategoryRepository.save(hemaCat);

        createLabTest(hospA.getId(), hemaCat.getId(), "CBC", "Complete Blood Count (CBC)", "Whole Blood", new BigDecimal("450.00"));
        createLabTest(hospA.getId(), hemaCat.getId(), "LIPID", "Lipid Profile", "Serum", new BigDecimal("750.00"));

        createScanService(hospA.getId(), "XRAY-CHEST", "Chest X-Ray (PA View)", "X-Ray", new BigDecimal("600.00"));
        createScanService(hospA.getId(), "MRI-BRAIN", "MRI Brain Plain", "MRI Scan", new BigDecimal("5500.00"));

        // 4. Hospital B Admin & Doctor (for multi-tenant isolation demonstration)
        createUser(hospB.getId(), "admin@metroheart.local", "Sandeep Iyer", "+919800000020", pwdHash, "HOSPITAL_ADMIN");
        Department cardioB = createDepartment(hospB.getId(), "CARD", "Cardiology", "Cardiac Sciences", "Mon-Sat 09:00-18:00");
        User docUserB = createUser(hospB.getId(), "doctor@metroheart.local", "Dr. Nisha Kapoor", "+919800000021", pwdHash, "DOCTOR");
        createDoctor(hospB.getId(), docUserB.getId(), cardioB.getId(), "DOC-2001", "Nisha Kapoor",
                "MD, FACC", "Senior Cardiologist", 16, 20, new BigDecimal("1000.00"));

        // 5. Global Patient
        User patUser = createUser(null, "patient@mednexus.local", "Aarav Sharma", "+919900112233", pwdHash, "PATIENT");
        Patient pat = new Patient();
        pat.setUserId(patUser.getId());
        pat.setGlobalPatientId("PAT-900001");
        pat.setFullName("Aarav Sharma");
        pat.setEmail("patient@mednexus.local");
        pat.setMobileNumber("+919900112233");
        pat.setDateOfBirth(LocalDate.of(1992, 5, 14));
        pat.setGender("MALE");
        pat.setAddress("12 Koramangala 4th Block, Bengaluru");
        pat.setEmergencyContact("Sneha Sharma (+919900112244)");
        pat.setBloodGroup("O+");
        pat.setAllergies("Penicillin");
        pat.setIdentityHash(identityHelper.computeIdentityHash(pat.getFullName(), pat.getDateOfBirth(), pat.getMobileNumber()));
        pat = patientRepository.save(pat);

        HospitalPatient hp = new HospitalPatient();
        hp.setHospitalId(hospA.getId());
        hp.setPatientId(pat.getId());
        hp.setHospitalMrn("MRN-100001");
        hp.setRegisteredVia("MOBILE_APP");
        hospitalPatientRepository.save(hp);

        log.info("MedNexus demo seed completed successfully.");
    }

    private User createUser(UUID hospitalId, String email, String fullName, String phone, String pwdHash, String roleCode) {
        Role role = roleRepository.findByCode(roleCode).orElseThrow();
        User u = new User();
        u.setHospitalId(hospitalId);
        u.setEmail(email);
        u.setFullName(fullName);
        u.setPhone(phone);
        u.setPasswordHash(pwdHash);
        u.setStatus("ACTIVE");
        u.setRoles(Set.of(role));
        return userRepository.save(u);
    }

    private Hospital createHospital(String code, String name, String type, String addr, String city, String state,
                                    String country, String phone, String email, String regNo, String hours, String emergency) {
        Hospital h = new Hospital();
        h.setHospitalCode(code);
        h.setName(name);
        h.setHospitalType(type);
        h.setAddress(addr);
        h.setCity(city);
        h.setState(state);
        h.setCountry(country);
        h.setPhone(phone);
        h.setEmail(email);
        h.setRegistrationNumber(regNo);
        h.setOpeningHours(hours);
        h.setEmergencyContact(emergency);
        h.setStatus("ACTIVE");
        return hospitalRepository.save(h);
    }

    private Department createDepartment(UUID hospitalId, String code, String name, String desc, String schedule) {
        Department d = new Department();
        d.setHospitalId(hospitalId);
        d.setCode(code);
        d.setName(name);
        d.setDescription(desc);
        d.setScheduleSummary(schedule);
        return departmentRepository.save(d);
    }

    private Doctor createDoctor(UUID hospitalId, UUID userId, UUID deptId, String code, String name,
                                String qual, String spec, int exp, int limit, BigDecimal fee) {
        Doctor doc = new Doctor();
        doc.setHospitalId(hospitalId);
        doc.setUserId(userId);
        doc.setDepartmentId(deptId);
        doc.setDoctorCode(code);
        doc.setFullName(name);
        doc.setQualification(qual);
        doc.setSpecialization(spec);
        doc.setExperienceYears(exp);
        doc.setDailyTokenLimit(limit);
        doc.setConsultationFee(fee);
        return doctorRepository.save(doc);
    }

    private void createNurse(UUID hospitalId, UUID userId, UUID deptId, String code, String name, String schedule) {
        Nurse n = new Nurse();
        n.setHospitalId(hospitalId);
        n.setUserId(userId);
        n.setDepartmentId(deptId);
        n.setNurseCode(code);
        n.setFullName(name);
        n.setDutySchedule(schedule);
        nurseRepository.save(n);
    }

    private void createStaff(UUID hospitalId, UUID userId, UUID deptId, String code, String type) {
        HospitalStaff s = new HospitalStaff();
        s.setHospitalId(hospitalId);
        s.setUserId(userId);
        s.setDepartmentId(deptId);
        s.setStaffCode(code);
        s.setStaffType(type);
        staffRepository.save(s);
    }

    private void createFacility(UUID hospitalId, String code, String name, String type, int limit, BigDecimal fee) {
        HospitalFacility f = new HospitalFacility();
        f.setHospitalId(hospitalId);
        f.setFacilityCode(code);
        f.setName(name);
        f.setFacilityType(type);
        f.setBookingStartTime(LocalTime.of(8, 0));
        f.setBookingEndTime(LocalTime.of(20, 0));
        f.setDailyTokenLimit(limit);
        f.setFee(fee);
        facilityRepository.save(f);
    }

    private void createLabTest(UUID hospitalId, UUID catId, String code, String name, String sampleType, BigDecimal price) {
        LabTest t = new LabTest();
        t.setHospitalId(hospitalId);
        t.setCategoryId(catId);
        t.setTestCode(code);
        t.setName(name);
        t.setSampleType(sampleType);
        t.setPrice(price);
        labTestRepository.save(t);
    }

    private void createScanService(UUID hospitalId, String code, String name, String modality, BigDecimal price) {
        ScanServiceEntity s = new ScanServiceEntity();
        s.setHospitalId(hospitalId);
        s.setServiceCode(code);
        s.setName(name);
        s.setModality(modality);
        s.setPrice(price);
        s.setWorkingHours("08:00 - 20:00");
        scanServiceRepository.save(s);
    }
}
