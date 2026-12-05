package com.utm.campushub.identity.auth;

import com.utm.campushub.common.exception.BizException;
import com.utm.campushub.common.response.ErrorCode;
import com.utm.campushub.identity.auth.AuthDtos.*;
import com.utm.campushub.identity.security.JwtService;
import com.utm.campushub.identity.user.User;
import com.utm.campushub.identity.user.UserRepository;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final StringRedisTemplate redisTemplate;

    public TokenResponse login(LoginRequest req) {
        User user = userRepository.findByMatricNo(req.matricNo().trim().toUpperCase())
                .orElseThrow(() -> new BizException(ErrorCode.UNAUTHORIZED, "Invalid matric number or password"));

        if (!passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "Invalid matric number or password");
        }
        return issueTokens(user);
    }

    public TokenResponse register(RegisterRequest req) {
        String matric = req.matricNo().trim().toUpperCase();
        if (userRepository.existsByMatricNo(matric)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "Matric number already registered");
        }
        if (userRepository.existsByEmail(req.email().trim().toLowerCase())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "Email already registered");
        }

        User user = User.builder()
                .matricNo(matric)
                .email(req.email().trim().toLowerCase())
                .fullName(req.fullName().trim())
                .passwordHash(passwordEncoder.encode(req.password()))
                .role("STUDENT")
                .creditScore(100)
                .build();
        userRepository.save(user);
        return issueTokens(user);
    }

    public TokenResponse refresh(RefreshRequest req) {
        try {
            Claims claims = jwtService.parseClaims(req.refreshToken());
            if (!"REFRESH".equals(claims.get("type", String.class))) {
                throw new BizException(ErrorCode.UNAUTHORIZED, "Invalid refresh token");
            }
            User user = userRepository.findByMatricNo(claims.getSubject())
                    .orElseThrow(() -> new BizException(ErrorCode.UNAUTHORIZED, "User not found"));
            return issueTokens(user);
        } catch (Exception ex) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "Refresh token expired or invalid");
        }
    }

    public void logout(String bearerHeader) {
        if (bearerHeader != null && bearerHeader.startsWith("Bearer ")) {
            try {
                Claims claims = jwtService.parseClaims(bearerHeader.substring(7));
                long ttlMs = claims.getExpiration().getTime() - System.currentTimeMillis();
                if (ttlMs > 0) {
                    redisTemplate.opsForValue().set(
                            "campushub:jwt:blacklist:" + claims.getId(),
                            "REVOKED",
                            Duration.ofMillis(ttlMs));
                }
            } catch (Exception ignored) {
            }
        }
    }

    public UserProfileResponse getProfile(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "User not found"));
        return toProfile(user);
    }

    private TokenResponse issueTokens(User user) {
        return new TokenResponse(
                jwtService.generateAccessToken(user),
                jwtService.generateRefreshToken(user),
                jwtService.getAccessExpMs(),
                toProfile(user)
        );
    }

    private UserProfileResponse toProfile(User u) {
        return new UserProfileResponse(
                u.getId(), u.getMatricNo(), u.getEmail(), u.getFullName(),
                u.getRole(), u.getClubId(), u.getCreditScore()
        );
    }
}
