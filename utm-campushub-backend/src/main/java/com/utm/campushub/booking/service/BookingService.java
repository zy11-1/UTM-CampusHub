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
import com.utm.campushub.identity.security.UserPrincipal;
import com.utm.campushub.identity.user.User;
import com.utm.campushub.identity.user.UserRepository;
import com.utm.campushub.resource.domain.Resource;
import com.utm.campushub.resource.domain.SlotInventory;
import com.utm.campushub.resource.repository.ResourceRepository;
import com.utm.campushub.resource.repository.SlotInventoryRepository;
import com.utm.campushub.resource.service.ResourceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class BookingService {

    private final BookingRepository bookingRepository;
    private final WaitlistRepository waitlistRepository;
    private final SlotInventoryRepository slotRepository;
    private final ResourceRepository resourceRepository;
    private final UserRepository userRepository;
    private final BookingPersistenceHelper persistenceHelper;
    private final WaitlistPromotionService waitlistPromotionService;
    private final BookingRuleChain ruleChain;
    private final StringRedisTemplate redisTemplate;
    private final DefaultRedisScript<Long> deductStockScript;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public BookingResponse createBooking(Long userId, Long slotId, String idempotencyKey) {
        String effectiveIdemKey = (idempotencyKey != null && !idempotencyKey.isBlank())
                ? idempotencyKey : UUID.randomUUID().toString();

        Optional<Booking> existing = bookingRepository.findByIdempotencyKeyAndUserId(effectiveIdemKey, userId);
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

            Booking booking = persistenceHelper.persistBookingAndOutbox(
                    user, resource, slot, effectiveIdemKey, "BOOKING_CONFIRMED");
            eventPublisher.publishEvent(new BookingConfirmedEvent(
                    booking.getId(), booking.getBookingNo(), userId, resource.getId(), slotId));
            return toBookingResponse(booking, user, resource, slot);
        } catch (Exception ex) {
            // Compensate Redis counters if DB persistence fails
            redisTemplate.opsForValue().increment(ResourceService.stockRedisKey(slotId), 1);
            decrementUserBookedSafely(slotId, userId);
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
        entry.setCreatedAt(Instant.now());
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

        int cancelled = bookingRepository.cancelIfConfirmed(bookingId, userId, Instant.now());
        if (cancelled == 0) {
            throw new BizException(ErrorCode.INVALID_BOOKING_STATE, "Only CONFIRMED bookings can be cancelled");
        }
        booking.setStatus("CANCELLED");

        // Release DB quota inside TX; Redis sync and waitlist promotion run after commit.
        slotRepository.incrementQuota(booking.getSlotId(), 1);
        eventPublisher.publishEvent(new QuotaReleasedEvent(booking.getResourceId(), booking.getSlotId(), 1, userId));
        return toBookingResponse(booking);
    }

    @Transactional
    public BookingResponse checkInByQr(String qrToken, UserPrincipal principal) {
        Booking booking = bookingRepository.findByQrToken(qrToken.trim())
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "Invalid QR verification token"));

        verifyBookingClubAccess(principal, booking.getResourceId());

        if (!"CONFIRMED".equals(booking.getStatus())) {
            throw new BizException(ErrorCode.INVALID_BOOKING_STATE,
                    "Booking status is " + booking.getStatus() + ", cannot check in");
        }

        Instant now = Instant.now();
        int updated = bookingRepository.checkInIfConfirmed(booking.getId(), now);
        if (updated == 0) {
            throw new BizException(ErrorCode.INVALID_BOOKING_STATE, "Booking is no longer CONFIRMED");
        }
        booking.setStatus("CHECKED_IN");
        booking.setCheckedInAt(now);

        eventPublisher.publishEvent(new BookingCheckedInEvent(
                booking.getId(), booking.getBookingNo(), booking.getUserId()));
        return toBookingResponse(booking);
    }

    @Transactional
    public BookingResponse markNoShow(Long bookingId, UserPrincipal principal) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "Booking not found"));

        verifyBookingClubAccess(principal, booking.getResourceId());

        if (!"CONFIRMED".equals(booking.getStatus())) {
            throw new BizException(ErrorCode.INVALID_BOOKING_STATE, "Only CONFIRMED bookings can be marked as NO_SHOW");
        }

        int updated = bookingRepository.markNoShowIfConfirmed(bookingId, Instant.now());
        if (updated == 0) {
            throw new BizException(ErrorCode.INVALID_BOOKING_STATE, "Only CONFIRMED bookings can be marked as NO_SHOW");
        }
        booking.setStatus("NO_SHOW");

        eventPublisher.publishEvent(new BookingNoShowEvent(
                booking.getId(), booking.getBookingNo(), booking.getUserId()));
        return toBookingResponse(booking);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onQuotaReleased(QuotaReleasedEvent event) {
        WaitlistPromotionService.PromotionBatchResult result = waitlistPromotionService
                .promoteWaitlistBatch(event.resourceId(), event.slotId(), event.releasedCount());

        if (event.releasedByUserId() != null) {
            decrementUserBookedSafely(event.slotId(), event.releasedByUserId());
        }

        for (Booking promoted : result.promotedBookings()) {
            redisTemplate.opsForHash().increment(
                    ResourceService.userBookedRedisKey(event.slotId()),
                    String.valueOf(promoted.getUserId()),
                    1
            );
            eventPublisher.publishEvent(new WaitlistPromotedEvent(
                    promoted.getId(), promoted.getBookingNo(), promoted.getUserId(), event.slotId()));
        }

        if (result.remainingUnpromotedCount() > 0) {
            String stockKey = ResourceService.stockRedisKey(event.slotId());
            if (Boolean.TRUE.equals(redisTemplate.hasKey(stockKey))) {
                redisTemplate.opsForValue().increment(stockKey, result.remainingUnpromotedCount());
            } else {
                redisTemplate.opsForValue().set(stockKey, String.valueOf(result.latestAvailableQuota()));
            }
        }
    }

    private void decrementUserBookedSafely(Long slotId, Long userId) {
        String userBookedKey = ResourceService.userBookedRedisKey(slotId);
        String userField = String.valueOf(userId);
        Object rawCount = redisTemplate.opsForHash().get(userBookedKey, userField);
        if (rawCount == null) {
            return;
        }
        long current = Long.parseLong(rawCount.toString());
        if (current > 1) {
            redisTemplate.opsForHash().increment(userBookedKey, userField, -1);
        } else {
            redisTemplate.opsForHash().delete(userBookedKey, userField);
        }
    }

    public List<BookingResponse> listUserBookings(Long userId) {
        return toBookingResponses(bookingRepository.findByUserIdOrderByCreatedAtDesc(userId));
    }

    public List<BookingResponse> listAllBookings(UserPrincipal principal) {
        if ("SUPER_ADMIN".equalsIgnoreCase(principal.getRole())) {
            return toBookingResponses(bookingRepository.findAllByOrderByCreatedAtDesc());
        }
        if (principal.getClubId() == null) {
            return List.of();
        }
        List<Long> clubResourceIds = resourceRepository.findByClubId(principal.getClubId()).stream()
                .map(Resource::getId)
                .toList();
        if (clubResourceIds.isEmpty()) {
            return List.of();
        }
        return toBookingResponses(bookingRepository.findByResourceIdInOrderByCreatedAtDesc(clubResourceIds));
    }

    private void verifyBookingClubAccess(UserPrincipal principal, Long resourceId) {
        if ("SUPER_ADMIN".equalsIgnoreCase(principal.getRole())) {
            return;
        }
        Resource resource = resourceRepository.findById(resourceId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "Resource not found"));
        if (principal.getClubId() == null || !principal.getClubId().equals(resource.getClubId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "You cannot manage bookings for another club's resource");
        }
    }

    public List<WaitlistResponse> listUserWaitlist(Long userId) {
        return toWaitlistResponses(waitlistRepository.findByUserIdOrderByCreatedAtDesc(userId));
    }

    private List<BookingResponse> toBookingResponses(List<Booking> bookings) {
        if (bookings.isEmpty()) {
            return List.of();
        }
        Set<Long> userIds = bookings.stream().map(Booking::getUserId).collect(Collectors.toSet());
        Set<Long> resourceIds = bookings.stream().map(Booking::getResourceId).collect(Collectors.toSet());
        Set<Long> slotIds = bookings.stream().map(Booking::getSlotId).collect(Collectors.toSet());

        Map<Long, User> users = userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
        Map<Long, Resource> resources = resourceRepository.findAllById(resourceIds).stream()
                .collect(Collectors.toMap(Resource::getId, Function.identity()));
        Map<Long, SlotInventory> slots = slotRepository.findAllById(slotIds).stream()
                .collect(Collectors.toMap(SlotInventory::getId, Function.identity()));

        return bookings.stream()
                .map(b -> toBookingResponse(
                        b,
                        users.get(b.getUserId()),
                        resources.get(b.getResourceId()),
                        slots.get(b.getSlotId())))
                .toList();
    }

    private List<WaitlistResponse> toWaitlistResponses(List<WaitlistEntry> entries) {
        if (entries.isEmpty()) {
            return List.of();
        }
        Set<Long> slotIds = entries.stream().map(WaitlistEntry::getSlotId).collect(Collectors.toSet());
        Map<Long, SlotInventory> slots = slotRepository.findAllById(slotIds).stream()
                .collect(Collectors.toMap(SlotInventory::getId, Function.identity()));
        Set<Long> resourceIds = slots.values().stream()
                .map(SlotInventory::getResourceId)
                .collect(Collectors.toSet());
        Map<Long, Resource> resources = resourceIds.isEmpty()
                ? Map.of()
                : resourceRepository.findAllById(resourceIds).stream()
                        .collect(Collectors.toMap(Resource::getId, Function.identity()));

        return entries.stream()
                .map(w -> {
                    SlotInventory slot = slots.get(w.getSlotId());
                    Resource res = slot != null ? resources.get(slot.getResourceId()) : null;
                    return toWaitlistResponse(w, slot, res);
                })
                .toList();
    }

    private BookingResponse toBookingResponse(Booking b) {
        User user = userRepository.findById(b.getUserId()).orElse(null);
        Resource res = resourceRepository.findById(b.getResourceId()).orElse(null);
        SlotInventory slot = slotRepository.findById(b.getSlotId()).orElse(null);
        return toBookingResponse(b, user, res, slot);
    }

    private BookingResponse toBookingResponse(Booking b, User user, Resource res, SlotInventory slot) {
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
        return toWaitlistResponse(w, slot, res);
    }

    private WaitlistResponse toWaitlistResponse(WaitlistEntry w, SlotInventory slot, Resource res) {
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
