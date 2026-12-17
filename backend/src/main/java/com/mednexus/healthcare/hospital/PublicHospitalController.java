package com.mednexus.healthcare.hospital;

import com.mednexus.healthcare.common.ApiResponse;
import com.mednexus.healthcare.common.ResourceNotFoundException;
import com.mednexus.healthcare.lab.LabTest;
import com.mednexus.healthcare.lab.LabTestRepository;
import com.mednexus.healthcare.scan.ScanServiceEntity;
import com.mednexus.healthcare.scan.ScanServiceRepository;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/public/hospitals")
public class PublicHospitalController {

    private final HospitalRepository hospitalRepository;
    private final DepartmentRepository departmentRepository;
    private final DoctorRepository doctorRepository;
    private final HospitalFacilityRepository facilityRepository;
    private final LabTestRepository labTestRepository;
    private final ScanServiceRepository scanServiceRepository;

    public PublicHospitalController(
            HospitalRepository hospitalRepository,
            DepartmentRepository departmentRepository,
            DoctorRepository doctorRepository,
            HospitalFacilityRepository facilityRepository,
            LabTestRepository labTestRepository,
            ScanServiceRepository scanServiceRepository
    ) {
        this.hospitalRepository = hospitalRepository;
        this.departmentRepository = departmentRepository;
        this.doctorRepository = doctorRepository;
        this.facilityRepository = facilityRepository;
        this.labTestRepository = labTestRepository;
        this.scanServiceRepository = scanServiceRepository;
    }

    @GetMapping
    public ApiResponse<List<Hospital>> searchHospitals(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String city
    ) {
        List<Hospital> active = (city != null && !city.isBlank())
                ? hospitalRepository.findByStatusAndCityIgnoreCaseOrderByNameAsc("ACTIVE", city.trim())
                : hospitalRepository.findByStatusOrderByCreatedAtDesc("ACTIVE");

        if (query != null && !query.isBlank()) {
            String q = query.trim().toLowerCase();
            active = active.stream()
                    .filter(h -> h.getName().toLowerCase().contains(q)
                            || h.getCity().toLowerCase().contains(q)
                            || h.getHospitalType().toLowerCase().contains(q))
                    .toList();
        }
        return ApiResponse.ok(active);
    }

    @GetMapping("/{hospitalId}")
    public ApiResponse<Map<String, Object>> getHospitalDetails(@PathVariable UUID hospitalId) {
        Hospital h = hospitalRepository.findById(hospitalId)
                .orElseThrow(() -> new ResourceNotFoundException("Hospital not found"));
        List<Department> departments = departmentRepository.findByHospitalIdAndActiveTrueOrderByNameAsc(hospitalId);
        List<Doctor> doctors = doctorRepository.findByHospitalIdAndActiveTrueOrderByFullNameAsc(hospitalId);
        List<HospitalFacility> facilities = facilityRepository.findByHospitalIdAndActiveTrueOrderByNameAsc(hospitalId);
        List<LabTest> labTests = labTestRepository.findByHospitalIdAndActiveTrueOrderByNameAsc(hospitalId);
        List<ScanServiceEntity> scanServices = scanServiceRepository.findByHospitalIdAndActiveTrueOrderByNameAsc(hospitalId);

        return ApiResponse.ok(Map.of(
                "hospital", h,
                "departments", departments,
                "doctors", doctors,
                "facilities", facilities,
                "labTests", labTests,
                "scanServices", scanServices
        ));
    }
}
