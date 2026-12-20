package com.utm.campushub.booking.event;

public class BookingEvents {
    public record BookingConfirmedEvent(Long bookingId, String bookingNo, Long userId, Long resourceId, Long slotId) {}
    public record BookingCheckedInEvent(Long bookingId, String bookingNo, Long userId) {}
    public record BookingNoShowEvent(Long bookingId, String bookingNo, Long userId) {}
    public record QuotaReleasedEvent(Long resourceId, Long slotId, int releasedCount, Long releasedByUserId) {}
    public record WaitlistPromotedEvent(Long bookingId, String bookingNo, Long userId, Long slotId) {}
}
