package com.mednexus.healthcare.auth;

import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

public final class AuthDtos {

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password
    ) {}

    public record RefreshRequest(
            @NotBlank String refreshToken
    ) {}

    public record PatientRegisterRequest(
            @NotBlank @Size(min = 2, max = 160) String fullName,
            @NotBlank @Email String email,
            @NotBlank @Size(min = 8, max = 32) String mobileNumber,
            @NotNull LocalDate dateOfBirth,
            @NotBlank String gender,
            String address,
            String emergencyContact,
            String bloodGroup,
            String allergies,
            @NotBlank @Size(min = 8, max = 100) String password
    ) {}

    public record PasswordResetRequest(@NotBlank @Email String email) {}

    public record PasswordResetConfirmRequest(
            @NotBlank String token,
            @NotBlank @Size(min = 8, max = 100) String newPassword
    ) {}

    public record FcmTokenRequest(@NotBlank String fcmToken) {}

    public record UserProfileDto(
            UUID userId,
            String email,
            String fullName,
            String phone,
            UUID hospitalId,
            UUID patientId,
            String globalPatientId,
            String status,
            Set<String> roles,
            Set<String> permissions
    ) {}

    public record AuthResponse(
            String accessToken,
            String refreshToken,
            UserProfileDto user
    ) {}
}
