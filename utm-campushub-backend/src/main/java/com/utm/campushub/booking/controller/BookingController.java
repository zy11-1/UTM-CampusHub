package com.utm.campushub.booking.controller;

import com.utm.campushub.booking.dto.BookingDtos.*;
import com.utm.campushub.booking.service.BookingService;
import com.utm.campushub.common.annotation.Idempotent;
import com.utm.campushub.common.response.ApiResponse;
import com.utm.campushub.identity.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/bookings")
@RequiredArgsConstructor
public class BookingController {

    private final BookingService bookingService;

    @PostMapping
    @Idempotent(expireSeconds = 15)
    public ApiResponse<BookingResponse> createBooking(
            @Valid @RequestBody CreateBookingRequest request,
            @RequestHeader(value = "X-Idempotency-Key", required = false) String idempotencyKey,
            @AuthenticationPrincipal UserPrincipal principal) {
        BookingResponse res = bookingService.createBooking(principal.getId(), request.slotId(), idempotencyKey);
        return ApiResponse.ok("Booking confirmed", res);
    }

    @PostMapping("/waitlist")
    public ApiResponse<WaitlistResponse> joinWaitlist(
            @Valid @RequestBody CreateBookingRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok("Added to FIFO waitlist", bookingService.joinWaitlist(principal.getId(), request.slotId()));
    }

    @GetMapping("/my")
    public ApiResponse<List<BookingResponse>> myBookings(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(bookingService.listUserBookings(principal.getId()));
    }

    @GetMapping("/waitlist/my")
    public ApiResponse<List<WaitlistResponse>> myWaitlist(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(bookingService.listUserWaitlist(principal.getId()));
    }

    @GetMapping("/all")
    @PreAuthorize("hasAnyRole('CLUB_ADMIN', 'SUPER_ADMIN')")
    public ApiResponse<List<BookingResponse>> allBookings(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(bookingService.listAllBookings(principal));
    }

    @PostMapping("/{bookingId}/cancel")
    public ApiResponse<BookingResponse> cancelBooking(
            @PathVariable Long bookingId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok("Booking cancelled", bookingService.cancelBooking(principal.getId(), bookingId));
    }

    @PostMapping("/check-in")
    @PreAuthorize("hasAnyRole('CLUB_ADMIN', 'SUPER_ADMIN')")
    public ApiResponse<BookingResponse> checkIn(
            @Valid @RequestBody CheckInRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok("Check-in verified (+2 credit score)",
                bookingService.checkInByQr(request.qrToken(), principal));
    }

    @PostMapping("/{bookingId}/no-show")
    @PreAuthorize("hasAnyRole('CLUB_ADMIN', 'SUPER_ADMIN')")
    public ApiResponse<BookingResponse> markNoShow(
            @PathVariable Long bookingId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok("Marked as NO_SHOW (-15 credit score)",
                bookingService.markNoShow(bookingId, principal));
    }
}
