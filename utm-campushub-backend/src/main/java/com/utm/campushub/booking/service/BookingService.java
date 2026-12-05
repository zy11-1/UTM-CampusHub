package com.utm.campushub.booking.service;

import com.utm.campushub.booking.domain.Booking;
import com.utm.campushub.booking.domain.WaitlistEntry;
import com.utm.campushub.booking.dto.BookingDtos.*;
import com.utm.campushub.booking.engine.BookingContext;
import com.utm.campushub.booking.engine.BookingRuleChain;
import com.utm.campushub.booking.event.BookingEvents.*;
import com.utm.campushub.booking.repository.BookingRepository;
import com.utm.campushub.booking.repository.WaitlistRepository;
import com.utm.campushub.common.exception.BizException;
import com.utm.campushub.common.response.ErrorCode;
import com.utm.campushub.identity.user.User;
import com.utm.campushub.identity.user.UserRepository;
import com.utm.campushub.notification.outbox.OutboxEvent;
import com.utm.campushub.notification.outbox.OutboxEventRepository;
import com.utm.campushub.resource.domain.Resource;
import com.utm.campushub.resource.domain.SlotInventory;
import com.utm.campushub.resource.repository.ResourceRepository;
import com.utm.campushub.resource.repository.SlotInventoryRepository;
import com.utm.campushub.resource.service.ResourceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class BookingService {

    private final BookingRepository bookingRepository;
    private final WaitlistRepository waitlistRepository;
    private final SlotInventoryRepository slotRepository;
    private final ResourceRepository resourceRepository;
    private final UserRepository userRepository;
    private final OutboxEventRepository outboxRepository;
    private final BookingRuleChain ruleChain;
    private final StringRedisTemplate redisTemplate;
    private final DefaultRedisScript<Long> deductStockScript;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public BookingResponse createBooking(Long userId, Long slotId, String idempotencyKey) {
        String effectiveIdemKey = (idempotencyKey != null && !idempotencyKey.isBlank())
                ? idempotencyKey : UUID.randomUUID().toString();

        Optional<Booking> existing = bookingRepository.findByIdempotencyKey(effectiveIdemKey);
        if (existing.isPresent()) {
            return toBookingResponse(existing.get());
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "User not found"));
        SlotInventory slot = slotRepository.findById(slotId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "Slot not found"));
        Resource resource = resourceRepository.findById(slot.getResourceId())
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "Resource not found"));

        // 1. Chain of Responsibility rule validation
        ruleChain.execute(new BookingContext(user, resource, slot));

        // 2. Atomic Redis Lua stock deduction
        Long luaResult = redisTemplate.execute(
                deductStockScript,
                List.of(ResourceService.stockRedisKey(slotId), ResourceService.userBookedRedisKey(slotId)),
                String.valueOf(userId),
                String.valueOf(resource.getMaxPerUser())
        );

        if (luaResult == null || luaResult == -1L) {
            throw new BizException(ErrorCode.STOCK_DEPLETED);
        }
        if (luaResult == -2L) {
            throw new BizException(ErrorCode.USER_LIMIT_EXCEEDED);
        }

        // 3. Persist DB stock deduction + Booking + OutboxEvent in single ACID transaction
        try {
            int updated = slotRepository.decrementQuotaSafely(slotId);
            if (updated == 0) {
                throw new BizException(ErrorCode.STOCK_DEPLETED);
            }

            Booking booking = persistBookingAndOutbox(user, resource, slot, effectiveIdemKey, "BOOKING_CONFIRMED");
            eventPublisher.publishEvent(new BookingConfirmedEvent(
                    booking.getId(), booking.getBookingNo(), userId, resource.getId(), slotId));
            return toBookingResponse(booking);
        } catch (Exception ex) {
            // Compensate Redis counters if DB persistence fails
            redisTemplate.opsForValue().increment(ResourceService.stockRedisKey(slotId), 1);
            redisTemplate.opsForHash().increment(ResourceService.userBookedRedisKey(slotId), String.valueOf(userId), -1);
            throw ex;
        }
    }

    @Transactional
    public WaitlistResponse joinWaitlist(Long userId, Long slotId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "User not found"));
        SlotInventory slot = slotRepository.findById(slotId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "Slot not found"));
        Resource resource = resourceRepository.findById(slot.getResourceId())
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "Resource not found"));

        ruleChain.execute(new BookingContext(user, resource, slot));

        if (slot.getAvailableQuota() > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "Quota is still available; please book directly");
        }

        Optional<WaitlistEntry> existing = waitlistRepository.findByUserIdAndSlotId(userId, slotId);
        if (existing.isPresent() && "WAITING".equals(existing.get().getStatus())) {
            throw new BizException(ErrorCode.ALREADY_IN_WAITLIST);
        }

        WaitlistEntry entry = existing.orElseGet(() -> WaitlistEntry.builder()
                .userId(userId)
                .slotId(slotId)
                .build());
        entry.setStatus("WAITING");
        waitlistRepository.save(entry);

        return toWaitlistResponse(entry);
    }

    @Transactional
    public BookingResponse cancelBooking(Long userId, Long bookingId) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "Booking not found"));

        if (!booking.getUserId().equals(userId)) {
            throw new BizException(ErrorCode.FORBIDDEN, "Cannot cancel another user's booking");
        }
        if (!"CONFIRMED".equals(booking.getStatus())) {
            throw new BizException(ErrorCode.INVALID_BOOKING_STATE, "Only CONFIRMED bookings can be cancelled");
        }

        booking.setStatus("CANCELLED");
        bookingRepository.save(booking);

        // Return stock to DB & Redis
        slotRepository.incrementQuota(booking.getSlotId(), 1);
        redisTemplate.opsForValue().increment(ResourceService.stockRedisKey(booking.getSlotId()), 1);
        redisTemplate.opsForHash().increment(ResourceService.userBookedRedisKey(booking.getSlotId()), String.valueOf(userId), -1);

        // Trigger waitlist auto-promotion
        eventPublisher.publishEvent(new QuotaReleasedEvent(booking.getResourceId(), booking.getSlotId()));
        return toBookingResponse(booking);
    }

    @Transactional
    public BookingResponse checkInByQr(String qrToken) {
        Booking booking = bookingRepository.findByQrToken(qrToken.trim())
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "Invalid QR verification token"));

        if (!"CONFIRMED".equals(booking.getStatus())) {
            throw new BizException(ErrorCode.INVALID_BOOKING_STATE,
                    "Booking status is " + booking.getStatus() + ", cannot check in");
        }

        booking.setStatus("CHECKED_IN");
        booking.setCheckedInAt(Instant.now());
        bookingRepository.save(booking);

        eventPublisher.publishEvent(new BookingCheckedInEvent(
                booking.getId(), booking.getBookingNo(), booking.getUserId()));
        return toBookingResponse(booking);
    }

    @Transactional
    public BookingResponse markNoShow(Long bookingId) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "Booking not found"));

        if (!"CONFIRMED".equals(booking.getStatus())) {
            throw new BizException(ErrorCode.INVALID_BOOKING_STATE, "Only CONFIRMED bookings can be marked as NO_SHOW");
        }

        booking.setStatus("NO_SHOW");
        bookingRepository.save(booking);

        eventPublisher.publishEvent(new BookingNoShowEvent(
                booking.getId(), booking.getBookingNo(), booking.getUserId()));
        return toBookingResponse(booking);
    }

    @EventListener
    @Transactional
    public void onQuotaReleased(QuotaReleasedEvent event) {
        Optional<WaitlistEntry> nextOpt = waitlistRepository
                .findFirstBySlotIdAndStatusOrderByCreatedAtAsc(event.slotId(), "WAITING");
        if (nextOpt.isEmpty()) {
            return;
        }

        WaitlistEntry entry = nextOpt.get();
        User user = userRepository.findById(entry.getUserId()).orElse(null);
        SlotInventory slot = slotRepository.findById(event.slotId()).orElse(null);
        Resource resource = resourceRepository.findById(event.resourceId()).orElse(null);
        if (user == null || slot == null || resource == null) {
            return;
        }

        Long luaResult = redisTemplate.execute(
                deductStockScript,
                List.of(ResourceService.stockRedisKey(slot.getId()), ResourceService.userBookedRedisKey(slot.getId())),
                String.valueOf(user.getId()),
                String.valueOf(resource.getMaxPerUser())
        );

        if (luaResult != null && luaResult == 1L) {
            int updated = slotRepository.decrementQuotaSafely(slot.getId());
            if (updated > 0) {
                entry.setStatus("PROMOTED");
                waitlistRepository.save(entry);
                Booking promoted = persistBookingAndOutbox(
                        user, resource, slot, "WL-" + entry.getId() + "-" + UUID.randomUUID(), "WAITLIST_PROMOTED");
                log.info("Waitlist entry {} auto-promoted to booking {}", entry.getId(), promoted.getBookingNo());
                eventPublisher.publishEvent(new WaitlistPromotedEvent(
                        promoted.getId(), promoted.getBookingNo(), user.getId(), slot.getId()));
            }
        }
    }

    public List<BookingResponse> listUserBookings(Long userId) {
        return bookingRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toBookingResponse)
                .toList();
    }

    public List<BookingResponse> listAllBookings() {
        return bookingRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(this::toBookingResponse)
                .toList();
    }

    public List<WaitlistResponse> listUserWaitlist(Long userId) {
        return waitlistRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toWaitlistResponse)
                .toList();
    }

    private Booking persistBookingAndOutbox(User user, Resource resource, SlotInventory slot,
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

    private BookingResponse toBookingResponse(Booking b) {
        User user = userRepository.findById(b.getUserId()).orElse(null);
        Resource res = resourceRepository.findById(b.getResourceId()).orElse(null);
        SlotInventory slot = slotRepository.findById(b.getSlotId()).orElse(null);
        return new BookingResponse(
                b.getId(),
                b.getBookingNo(),
                b.getUserId(),
                user != null ? user.getMatricNo() : "UNKNOWN",
                b.getResourceId(),
                res != null ? res.getTitle() : "Unknown Resource",
                res != null ? res.getLocation() : "",
                b.getSlotId(),
                slot != null ? slot.getSlotDate() : null,
                slot != null ? slot.getStartTime() : null,
                slot != null ? slot.getEndTime() : null,
                b.getStatus(),
                b.getQrToken(),
                b.getCheckedInAt(),
                b.getCreatedAt()
        );
    }

    private WaitlistResponse toWaitlistResponse(WaitlistEntry w) {
        SlotInventory slot = slotRepository.findById(w.getSlotId()).orElse(null);
        Resource res = (slot != null) ? resourceRepository.findById(slot.getResourceId()).orElse(null) : null;
        return new WaitlistResponse(
                w.getId(),
                w.getSlotId(),
                res != null ? res.getTitle() : "Unknown Resource",
                slot != null ? slot.getSlotDate() : null,
                slot != null ? slot.getStartTime() : null,
                slot != null ? slot.getEndTime() : null,
                w.getStatus(),
                w.getCreatedAt()
        );
    }
}
