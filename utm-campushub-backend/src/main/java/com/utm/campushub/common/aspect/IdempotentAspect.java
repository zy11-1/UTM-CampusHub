package com.utm.campushub.common.aspect;

import com.utm.campushub.common.annotation.Idempotent;
import com.utm.campushub.common.exception.BizException;
import com.utm.campushub.common.response.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Duration;

@Aspect
@Component
@RequiredArgsConstructor
public class IdempotentAspect {

    private final StringRedisTemplate redisTemplate;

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

        String redisKey = idempotent.prefix() + request.getMethod() + ":" + request.getRequestURI() + ":" + idemKey;
        Boolean acquired = redisTemplate.opsForValue()
                .setIfAbsent(redisKey, "LOCKED", Duration.ofSeconds(idempotent.expireSeconds()));

        if (Boolean.FALSE.equals(acquired)) {
            throw new BizException(ErrorCode.DUPLICATE_REQUEST);
        }

        try {
            return joinPoint.proceed();
        } catch (Throwable ex) {
            // Release key on failure so user can legitimately retry
            redisTemplate.delete(redisKey);
            throw ex;
        }
    }
}
