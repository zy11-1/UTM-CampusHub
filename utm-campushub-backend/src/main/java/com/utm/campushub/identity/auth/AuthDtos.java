package com.utm.campushub.identity.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class AuthDtos {

    public record LoginRequest(
            @NotBlank(message = "Matric/Staff ID is required") String matricNo,
            @NotBlank(message = "Password is required") String password
    ) {}

    public record RegisterRequest(
            @NotBlank(message = "UTM Matric number is required")
            @Pattern(
                    regexp = "^[AaBbMmPp]\\d{2}[A-Za-z]{2}\\d{4}$",
                    message = "Invalid UTM matric format (e.g. A22EC0108)"
            )
            String matricNo,

            @NotBlank(message = "UTM email is required")
            @Email(message = "Invalid email format")
            @Pattern(
                    regexp = "^[A-Za-z0-9._%+-]+@(graduate\\.)?utm\\.my$",
                    flags = Pattern.Flag.CASE_INSENSITIVE,
                    message = "Please use an official UTM email (@graduate.utm.my or @utm.my)"
            )
            String email,

            @NotBlank(message = "Full name is required")
            @Size(min = 2, max = 100, message = "Full name must be between 2 and 100 characters")
            String fullName,

            @NotBlank(message = "Password is required")
            @Size(min = 8, max = 64, message = "Password must be at least 8 characters")
            @Pattern(
                    regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$",
                    message = "Password must contain at least one letter and one number"
            )
            String password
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