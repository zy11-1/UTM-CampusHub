package com.utm.campushub.common.aspect;

import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.utm.campushub.common.annotation.Idempotent;
import com.utm.campushub.common.exception.BizException;
import com.utm.campushub.common.response.ErrorCode;
import com.utm.campushub.identity.security.UserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Duration;

@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class IdempotentAspect {

    private static final String PROCESSING_MARKER = "PROCESSING";
    private static final String DONE_PREFIX = "DONE:";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    @Around("@annotation(idempotent)")
    public Object around(ProceedingJoinPoint joinPoint, Idempotent idempotent) throws Throwable {
        ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs == null) {
            return joinPoint.proceed();
        }
        HttpServletRequest request = attrs.getRequest();
        String idemKey = request.getHeader("X-Idempotency-Key");
        if (idemKey == null || idemKey.isBlank()) {
            return joinPoint.proceed();
        }

        String userScope = resolveUserScope();
        String redisKey = idempotent.prefix() + userScope + ":" + request.getMethod() + ":" + request.getRequestURI() + ":" + idemKey.trim();
        Duration ttl = Duration.ofSeconds(idempotent.expireSeconds());

        Boolean acquired = redisTemplate.opsForValue().setIfAbsent(redisKey, PROCESSING_MARKER, ttl);
        if (Boolean.FALSE.equals(acquired)) {
            String cached = redisTemplate.opsForValue().get(redisKey);
            if (cached != null && cached.startsWith(DONE_PREFIX)) {
                try {
                    String json = cached.substring(DONE_PREFIX.length());
                    MethodSignature signature = (MethodSignature) joinPoint.getSignature();
                    JavaType returnType = objectMapper.getTypeFactory()
                            .constructType(signature.getMethod().getGenericReturnType());
                    return objectMapper.readValue(json, returnType);
                } catch (Exception ex) {
                    log.warn("Failed to deserialize cached idempotent response for key={}", redisKey, ex);
                }
            }
            throw new BizException(ErrorCode.DUPLICATE_REQUEST);
        }

        try {
            Object result = joinPoint.proceed();
            if (result != null) {
                try {
                    String payload = DONE_PREFIX + objectMapper.writeValueAsString(result);
                    redisTemplate.opsForValue().set(redisKey, payload, ttl);
                } catch (Exception ex) {
                    log.warn("Failed to cache idempotent response for key={}", redisKey, ex);
                }
            }
            return result;
        } catch (Throwable ex) {
            // Release lock on failure so user can legitimately retry
            redisTemplate.delete(redisKey);
            throw ex;
        }
    }

    private String resolveUserScope() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal principal) {
            return "u" + principal.getId();
        }
        return "anon";
    }
}
