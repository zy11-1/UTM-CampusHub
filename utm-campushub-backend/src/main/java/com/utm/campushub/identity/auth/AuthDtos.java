package com.utm.campushub.identity.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public class AuthDtos {

    public record LoginRequest(
            @NotBlank(message = "Matric/Staff ID is required") String matricNo,
            @NotBlank(message = "Password is required") String password
    ) {}

    public record RegisterRequest(
            @NotBlank String matricNo,
            @Email @NotBlank String email,
            @NotBlank String fullName,
            @NotBlank String password
    ) {}

    public record RefreshRequest(
            @NotBlank String refreshToken
    ) {}

    public record UserProfileResponse(
            Long id,
            String matricNo,
            String email,
            String fullName,
            String role,
            Long clubId,
            Integer creditScore
    ) {}

    public record TokenResponse(
            String accessToken,
            String refreshToken,
            long expiresInMs,
            UserProfileResponse user
    ) {}
}
