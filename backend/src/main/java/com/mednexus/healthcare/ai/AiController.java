package com.mednexus.healthcare.ai;

import com.mednexus.healthcare.common.ApiResponse;
import com.mednexus.healthcare.security.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/ai")
public class AiController {

    private final AiOrchestratorService aiService;

    public AiController(AiOrchestratorService aiService) {
        this.aiService = aiService;
    }

    @PostMapping("/super-admin")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<AiOrchestratorService.AiResponseDto> superAdminAi(
            @Valid @RequestBody AiOrchestratorService.AiQueryRequest req,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok(aiService.askSuperAdminAssistant(req, principal));
    }

    @PostMapping("/hospital-admin")
    @PreAuthorize("hasRole('HOSPITAL_ADMIN')")
    public ApiResponse<AiOrchestratorService.AiResponseDto> hospitalAdminAi(
            @Valid @RequestBody AiOrchestratorService.AiQueryRequest req,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok(aiService.askHospitalAdminAssistant(req, principal));
    }

    @PostMapping("/doctor")
    @PreAuthorize("hasAnyRole('DOCTOR','HOSPITAL_ADMIN')")
    public ApiResponse<AiOrchestratorService.AiResponseDto> doctorAi(
            @Valid @RequestBody AiOrchestratorService.AiQueryRequest req,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok(aiService.askDoctorAssistant(req, principal));
    }

    @PostMapping("/patient")
    @PreAuthorize("hasRole('PATIENT')")
    public ApiResponse<AiOrchestratorService.AiResponseDto> patientAi(
            @Valid @RequestBody AiOrchestratorService.AiQueryRequest req,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok(aiService.askPatientAssistant(req, principal));
    }

    @GetMapping("/history/{assistantRole}")
    public ApiResponse<List<AiConversation>> history(
            @PathVariable String assistantRole,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok(aiService.getHistory(principal, assistantRole));
    }
}
