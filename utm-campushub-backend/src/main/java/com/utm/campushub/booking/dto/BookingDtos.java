package com.utm.campushub.booking.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

public class BookingDtos {

    public record CreateBookingRequest(
            @NotNull Long slotId
    ) {}

    public record CheckInRequest(
            @NotBlank(message = "QR token is required") String qrToken
    ) {}

    public record BookingResponse(
            Long id,
            String bookingNo,
            Long userId,
            String userMatricNo,
            Long resourceId,
            String resourceTitle,
            String resourceLocation,
            Long slotId,
            LocalDate slotDate,
            LocalTime startTime,
            LocalTime endTime,
            String status,
            String qrToken,
            Instant checkedInAt,
            Instant createdAt
    ) {}

    public record WaitlistResponse(
            Long id,
            Long slotId,
            String resourceTitle,
            LocalDate slotDate,
            LocalTime startTime,
            LocalTime endTime,
            String status,
            Instant createdAt
    ) {}
}
