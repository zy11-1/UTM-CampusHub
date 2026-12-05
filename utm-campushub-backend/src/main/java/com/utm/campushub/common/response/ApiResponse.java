package com.utm.campushub.common.response;

import java.time.Instant;
import java.util.UUID;

public record ApiResponse<T>(
        int code,
        String message,
        T data,
        Instant timestamp,
        String traceId
) {
    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(ErrorCode.SUCCESS.getCode(), "OK", data, Instant.now(), shortTraceId());
    }

    public static <T> ApiResponse<T> ok(String message, T data) {
        return new ApiResponse<>(ErrorCode.SUCCESS.getCode(), message, data, Instant.now(), shortTraceId());
    }

    public static <T> ApiResponse<T> fail(ErrorCode errorCode, String customMessage) {
        String msg = (customMessage != null && !customMessage.isBlank()) ? customMessage : errorCode.getDefaultMessage();
        return new ApiResponse<>(errorCode.getCode(), msg, null, Instant.now(), shortTraceId());
    }

    private static String shortTraceId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}
