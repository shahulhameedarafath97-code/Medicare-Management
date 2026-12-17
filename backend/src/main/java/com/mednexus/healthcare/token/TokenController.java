package com.mednexus.healthcare.token;

import com.mednexus.healthcare.common.ApiResponse;
import com.mednexus.healthcare.security.TenantAccessService;
import com.mednexus.healthcare.security.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class TokenController {

    private final TokenService tokenService;
    private final TokenStreamService tokenStreamService;
    private final TenantAccessService tenantAccessService;

    public TokenController(
            TokenService tokenService,
            TokenStreamService tokenStreamService,
            TenantAccessService tenantAccessService
    ) {
        this.tokenService = tokenService;
        this.tokenStreamService = tokenStreamService;
        this.tenantAccessService = tenantAccessService;
    }

    @GetMapping("/public/tokens/availability")
    public ApiResponse<TokenService.TokenAvailabilityDto> availability(
            @RequestParam UUID hospitalId,
            @RequestParam String targetType,
            @RequestParam UUID targetId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ApiResponse.ok(tokenService.getAvailability(
                hospitalId, targetType, targetId, date != null ? date : LocalDate.now()));
    }

    @PostMapping("/tokens/book")
    @PreAuthorize("hasAnyRole('PATIENT','RECEPTIONIST','HOSPITAL_ADMIN','DOCTOR','NURSE','LAB_ADMIN','RADIOLOGY_ADMIN')")
    public ApiResponse<TokenService.TokenDetailDto> bookToken(
            @Valid @RequestBody TokenService.BookTokenRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok("Token booked successfully", tokenService.bookAppointmentAndToken(request, principal));
    }

    @GetMapping("/hospital/tokens")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','RECEPTIONIST','DOCTOR','NURSE','LAB_ADMIN','LAB_TECHNICIAN','RADIOLOGY_ADMIN','RADIOLOGY_TECHNICIAN','PHARMACIST')")
    public ApiResponse<List<TokenService.TokenDetailDto>> hospitalQueue(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) String targetType,
            @RequestParam(required = false) UUID targetId
    ) {
        return ApiResponse.ok(tokenService.listHospitalQueue(date, targetType, targetId));
    }

    @PatchMapping("/tokens/{tokenId}/status")
    @PreAuthorize("hasAnyRole('PATIENT','HOSPITAL_ADMIN','RECEPTIONIST','DOCTOR','NURSE','LAB_ADMIN','LAB_TECHNICIAN','RADIOLOGY_ADMIN','RADIOLOGY_TECHNICIAN','PHARMACIST')")
    public ApiResponse<TokenService.TokenDetailDto> updateStatus(
            @PathVariable UUID tokenId,
            @RequestParam String status,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok("Token status updated", tokenService.updateTokenStatus(tokenId, status, principal));
    }

    @GetMapping("/patient/tokens")
    @PreAuthorize("hasRole('PATIENT')")
    public ApiResponse<List<TokenService.TokenDetailDto>> myTokens(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(tokenService.listMyTokens(principal));
    }

    @GetMapping("/patient/appointments")
    @PreAuthorize("hasRole('PATIENT')")
    public ApiResponse<List<Map<String, Object>>> myAppointments(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(tokenService.listMyAppointments(principal));
    }

    @GetMapping(value = "/tokens/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamHospitalQueue(
            @RequestParam(required = false) UUID hospitalId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        UUID resolvedHospital = hospitalId != null ? hospitalId : tenantAccessService.requireCurrentHospitalId();
        return tokenStreamService.subscribe(resolvedHospital);
    }
}
