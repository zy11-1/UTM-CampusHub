package com.utm.campushub.identity.auth;

import com.utm.campushub.common.exception.BizException;
import com.utm.campushub.common.response.ErrorCode;
import com.utm.campushub.credit.domain.CreditLog;
import com.utm.campushub.credit.repository.CreditLogRepository;
import com.utm.campushub.identity.auth.AuthDtos.*;
import com.utm.campushub.identity.security.JwtService;
import com.utm.campushub.identity.user.User;
import com.utm.campushub.identity.user.UserRepository;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String REFRESH_KEY_PREFIX = "campushub:jwt:refresh:";
    private static final String ACCESS_BLACKLIST_PREFIX = "campushub:jwt:blacklist:";

    private final UserRepository userRepository;
    private final CreditLogRepository creditLogRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final StringRedisTemplate redisTemplate;
    private final DefaultRedisScript<Long> consumeRefreshTokenScript;

    public TokenResponse login(LoginRequest req) {
        User user = userRepository.findByMatricNo(req.matricNo().trim().toUpperCase())
                .orElseThrow(() -> new BizException(ErrorCode.UNAUTHORIZED, "Invalid matric number or password"));

        if (!passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "Invalid matric number or password");
        }
        assertUserActive(user);
        return issueTokens(user);
    }

    @Transactional
    public TokenResponse register(RegisterRequest req) {
        String matric = req.matricNo().trim().toUpperCase();
        String email = req.email().trim().toLowerCase();

        if (userRepository.existsByMatricNo(matric)) {
            throw new BizException(ErrorCode.MATRIC_ALREADY_EXISTS);
        }
        if (userRepository.existsByEmail(email)) {
            throw new BizException(ErrorCode.EMAIL_ALREADY_EXISTS);
        }

        User user = User.builder()
                .matricNo(matric)
                .email(email)
                .fullName(req.fullName().trim())
                .passwordHash(passwordEncoder.encode(req.password()))
                .role("STUDENT")
                .creditScore(100)
                .status("ACTIVE")
                .build();

        try {
            user = userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            throw new BizException(ErrorCode.MATRIC_ALREADY_EXISTS);
        }

        creditLogRepository.save(CreditLog.builder()
                .userId(user.getId())
                .delta(100)
                .balanceAfter(100)
                .reason("Initial credit allocation upon UTM student registration")
                .build());

        return issueTokens(user);
    }

    public TokenResponse refresh(RefreshRequest req) {
        Claims claims;
        try {
            claims = jwtService.parseClaims(req.refreshToken());
        } catch (Exception ex) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "Refresh token expired or invalid");
        }

        if (!"REFRESH".equals(claims.get("type", String.class))) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "Invalid refresh token");
        }

        String jti = claims.getId();
        if (jti == null || jti.isBlank()) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "Invalid refresh token");
        }

        Long consumed = redisTemplate.execute(
                consumeRefreshTokenScript,
                List.of(REFRESH_KEY_PREFIX + jti)
        );
        if (consumed == null || consumed != 1L) {
            log.warn("Rejected reused or revoked refresh token jti={} for subject={}", jti, claims.getSubject());
            throw new BizException(ErrorCode.UNAUTHORIZED, "Refresh token already used or revoked");
        }

        User user = userRepository.findByMatricNo(claims.getSubject())
                .orElseThrow(() -> new BizException(ErrorCode.UNAUTHORIZED, "User not found"));
        assertUserActive(user);
        return issueTokens(user);
    }

    public void logout(String bearerHeader, String refreshToken) {
        if (bearerHeader != null && bearerHeader.startsWith("Bearer ")) {
            revokeAccessToken(bearerHeader.substring(7));
        }
        if (refreshToken != null && !refreshToken.isBlank()) {
            revokeRefreshToken(refreshToken.trim());
        }
    }

    public UserProfileResponse getProfile(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "User not found"));
        return toProfile(user);
    }

    private void assertUserActive(User user) {
        if (!"ACTIVE".equalsIgnoreCase(user.getStatus())) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "Account is disabled");
        }
    }

    private void revokeAccessToken(String token) {
        try {
            Claims claims = jwtService.parseClaims(token);
            long ttlMs = claims.getExpiration().getTime() - System.currentTimeMillis();
            if (ttlMs > 0 && claims.getId() != null) {
                redisTemplate.opsForValue().set(
                        ACCESS_BLACKLIST_PREFIX + claims.getId(),
                        "REVOKED",
                        Duration.ofMillis(ttlMs));
            }
        } catch (Exception ignored) {
        }
    }

    private void revokeRefreshToken(String refreshToken) {
        try {
            Claims claims = jwtService.parseClaims(refreshToken);
            if ("REFRESH".equals(claims.get("type", String.class)) && claims.getId() != null) {
                long ttlMs = claims.getExpiration().getTime() - System.currentTimeMillis();
                if (ttlMs > 0) {
                    redisTemplate.opsForValue().set(
                            REFRESH_KEY_PREFIX + claims.getId(),
                            "REVOKED",
                            Duration.ofMillis(ttlMs));
                }
            }
        } catch (Exception ignored) {
        }
    }

    private TokenResponse issueTokens(User user) {
        String accessToken = jwtService.generateAccessToken(user);
        String refreshToken = jwtService.generateRefreshToken(user);
        Claims refreshClaims = jwtService.parseClaims(refreshToken);
        redisTemplate.opsForValue().set(
                REFRESH_KEY_PREFIX + refreshClaims.getId(),
                "ACTIVE",
                Duration.ofMillis(jwtService.getRefreshExpMs())
        );

        return new TokenResponse(
                accessToken,
                refreshToken,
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
