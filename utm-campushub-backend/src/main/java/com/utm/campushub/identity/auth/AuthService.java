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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final CreditLogRepository creditLogRepository;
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