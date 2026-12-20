package com.utm.campushub.booking.service;

import com.utm.campushub.booking.domain.Booking;
import com.utm.campushub.booking.repository.BookingRepository;
import com.utm.campushub.identity.user.User;
import com.utm.campushub.notification.outbox.OutboxEvent;
import com.utm.campushub.notification.outbox.OutboxEventRepository;
import com.utm.campushub.resource.domain.Resource;
import com.utm.campushub.resource.domain.SlotInventory;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.UUID;

/**
 * Persists confirmed bookings together with their transactional outbox events.
 */
@Component
@RequiredArgsConstructor
public class BookingPersistenceHelper {

    private final BookingRepository bookingRepository;
    private final OutboxEventRepository outboxRepository;

    public Booking persistBookingAndOutbox(User user, Resource resource, SlotInventory slot,
                                           String idemKey, String eventType) {
        String bookingNo = "BK" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
                + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        String qrToken = "QR-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();

        Booking booking = Booking.builder()
                .bookingNo(bookingNo)
                .userId(user.getId())
                .resourceId(resource.getId())
                .slotId(slot.getId())
                .idempotencyKey(idemKey)
                .status("CONFIRMED")
                .qrToken(qrToken)
                .build();
        bookingRepository.save(booking);

        OutboxEvent outbox = OutboxEvent.builder()
                .aggregateType("BOOKING")
                .aggregateId(booking.getBookingNo())
                .eventType(eventType)
                .payload(Map.of(
                        "userId", user.getId(),
                        "email", user.getEmail(),
                        "fullName", user.getFullName(),
                        "bookingNo", booking.getBookingNo(),
                        "resourceTitle", resource.getTitle(),
                        "qrToken", booking.getQrToken()
                ))
                .status("PENDING")
                .build();
        outboxRepository.save(outbox);
        return booking;
    }
}
