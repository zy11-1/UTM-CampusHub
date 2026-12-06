package com.utm.campushub.common.response;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {
    SUCCESS(200, "OK"),
    BAD_REQUEST(400, "Invalid request parameters"),
    UNAUTHORIZED(401, "Authentication required or token expired"),
    FORBIDDEN(403, "Insufficient permissions"),
    NOT_FOUND(404, "Requested resource not found"),
    DUPLICATE_REQUEST(409, "Duplicate submission detected, please do not repeat"),
    STOCK_DEPLETED(4001, "Slot quota is fully booked"),
    USER_LIMIT_EXCEEDED(4002, "You have reached the maximum booking limit for this resource"),
    CREDIT_SCORE_LOW(4003, "Credit score is below the minimum requirement"),
    INVALID_BOOKING_STATE(4004, "Operation not allowed in current booking status"),
    ALREADY_IN_WAITLIST(4005, "You are already in the waitlist for this slot"),
    MATRIC_ALREADY_EXISTS(4006, "This UTM matric number is already registered, please sign in"),
    EMAIL_ALREADY_EXISTS(4007, "This UTM campus email is already registered"),
    INTERNAL_ERROR(500, "Unexpected internal server error");

    private final int code;
    private final String defaultMessage;
}
