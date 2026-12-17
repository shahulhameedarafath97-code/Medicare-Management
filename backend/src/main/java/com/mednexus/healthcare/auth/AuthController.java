package com.mednexus.healthcare.auth;

import com.mednexus.healthcare.common.ApiResponse;
import com.mednexus.healthcare.security.UserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ApiResponse<AuthDtos.AuthResponse> login(
            @Valid @RequestBody AuthDtos.LoginRequest request,
            HttpServletRequest httpRequest
    ) {
        return ApiResponse.ok("Login successful", authService.login(request, httpRequest.getRemoteAddr()));
    }

    @PostMapping("/refresh")
    public ApiResponse<AuthDtos.AuthResponse> refresh(@Valid @RequestBody AuthDtos.RefreshRequest request) {
        return ApiResponse.ok("Token refreshed", authService.refresh(request));
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody(required = false) Map<String, String> body
    ) {
        if (principal != null) {
            String rt = body != null ? body.get("refreshToken") : null;
            authService.logout(principal.getUserId(), rt);
        }
        return ApiResponse.ok("Logged out", null);
    }

    @PostMapping("/patient/register")
    public ApiResponse<AuthDtos.AuthResponse> registerPatient(@Valid @RequestBody AuthDtos.PatientRegisterRequest request) {
        return ApiResponse.ok("Patient registered successfully", authService.registerPatient(request));
    }

    @PostMapping("/password-reset/request")
    public ApiResponse<Map<String, String>> requestReset(@Valid @RequestBody AuthDtos.PasswordResetRequest request) {
        String token = authService.requestPasswordReset(request.email());
        return ApiResponse.ok("Password reset requested", Map.of("status", "REQUESTED", "resetTokenPreview", token));
    }

    @PostMapping("/password-reset/confirm")
    public ApiResponse<Void> confirmReset(@Valid @RequestBody AuthDtos.PasswordResetConfirmRequest request) {
        authService.confirmPasswordReset(request);
        return ApiResponse.ok("Password updated successfully", null);
    }

    @GetMapping("/me")
    public ApiResponse<AuthDtos.UserProfileDto> me(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(authService.getCurrentProfile(principal.getUserId()));
    }

    @PutMapping("/fcm-token")
    public ApiResponse<Void> updateFcmToken(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody AuthDtos.FcmTokenRequest request
    ) {
        authService.updateFcmToken(principal.getUserId(), request.fcmToken());
        return ApiResponse.ok("FCM token updated", null);
    }
}
