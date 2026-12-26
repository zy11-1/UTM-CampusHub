package com.utm.campushub.booking.service;

import com.utm.campushub.booking.domain.Booking;
import com.utm.campushub.booking.domain.WaitlistEntry;
import com.utm.campushub.booking.engine.BookingContext;
import com.utm.campushub.booking.engine.BookingRuleChain;
import com.utm.campushub.booking.event.BookingEvents.QuotaReleasedEvent;
import com.utm.campushub.booking.event.BookingEvents.WaitlistPromotedEvent;
import com.utm.campushub.booking.repository.BookingRepository;
import com.utm.campushub.booking.repository.WaitlistRepository;
import com.utm.campushub.common.exception.BizException;
import com.utm.campushub.common.response.ErrorCode;
import com.utm.campushub.identity.security.UserPrincipal;
import com.utm.campushub.identity.user.User;
import com.utm.campushub.identity.user.UserRepository;
import com.utm.campushub.notification.outbox.OutboxEvent;
import com.utm.campushub.notification.outbox.OutboxEventRepository;
import com.utm.campushub.resource.domain.Resource;
import com.utm.campushub.resource.domain.SlotInventory;
import com.utm.campushub.resource.repository.ResourceRepository;
import com.utm.campushub.resource.repository.SlotInventoryRepository;
import com.utm.campushub.resource.service.ResourceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WaitlistAndQuotaConsistencyTest {

    @Mock private BookingRepository bookingRepository;
    @Mock private WaitlistRepository waitlistRepository;
    @Mock private SlotInventoryRepository slotRepository;
    @Mock private ResourceRepository resourceRepository;
    @Mock private UserRepository userRepository;
    @Mock private OutboxEventRepository outboxRepository;
    @Mock private BookingRuleChain ruleChain;
    @Mock private StringRedisTemplate redisTemplate;
    @Mock private ValueOperations<String, String> valueOps;
    @Mock private HashOperations<String, Object, Object> hashOps;
    @Mock private DefaultRedisScript<Long> deductStockScript;
    @Mock private ApplicationEventPublisher eventPublisher;

    private BookingPersistenceHelper persistenceHelper;
    private WaitlistPromotionService waitlistPromotionService;
    private BookingService bookingService;
    private ResourceService resourceService;

    private Resource sampleResource;
    private SlotInventory fullSlot;

    @BeforeEach
    void setUp() {
        persistenceHelper = new BookingPersistenceHelper(bookingRepository, outboxRepository);
        waitlistPromotionService = new WaitlistPromotionService(
                waitlistRepository, userRepository, resourceRepository, slotRepository, ruleChain, persistenceHelper
        );
        bookingService = new BookingService(
                bookingRepository, waitlistRepository, slotRepository, resourceRepository, userRepository,
                persistenceHelper, waitlistPromotionService, ruleChain, redisTemplate, deductStockScript, eventPublisher
        );
        resourceService = new ResourceService(resourceRepository, slotRepository, redisTemplate, eventPublisher);

        sampleResource = Resource.builder()
                .id(10L)
                .clubId(101L)
                .resourceType("VENUE")
                .title("Badminton Court A")
                .location("Sports Hall")
                .maxPerUser(1)
                .minCredit(60)
                .build();

        fullSlot = SlotInventory.builder()
                .id(20L)
                .resourceId(10L)
                .slotDate(LocalDate.now().plusDays(1))
                .startTime(LocalTime.of(18, 0))
                .endTime(LocalTime.of(20, 0))
                .totalQuota(4)
                .availableQuota(0)
                .build();
    }

    @Test
    void cancelBookingDefersRedisUpdateUntilAfterCommit() {
        Booking booking = Booking.builder()
                .id(100L)
                .bookingNo("BK20261212ABCDEF")
                .userId(1L)
                .resourceId(10L)
                .slotId(20L)
                .idempotencyKey("idem-1")
                .status("CONFIRMED")
                .qrToken("QR-123")
                .build();

        when(bookingRepository.findById(100L)).thenReturn(Optional.of(booking));
        when(bookingRepository.cancelIfConfirmed(eq(100L), eq(1L), any(Instant.class))).thenReturn(1);
        when(userRepository.findById(1L)).thenReturn(Optional.of(User.builder().id(1L).matricNo("A21EC0001").build()));
        when(resourceRepository.findById(10L)).thenReturn(Optional.of(sampleResource));
        when(slotRepository.findById(20L)).thenReturn(Optional.of(fullSlot));

        var response = bookingService.cancelBooking(1L, 100L);

        assertEquals("CANCELLED", response.status());
        verify(slotRepository).incrementQuota(20L, 1);
        verify(eventPublisher).publishEvent(new QuotaReleasedEvent(10L, 20L, 1, 1L));
        verifyNoInteractions(redisTemplate);
    }

    @Test
    void concurrentDoubleCancelIsRejectedByConditionalUpdate() {
        Booking booking = Booking.builder()
                .id(100L)
                .userId(1L)
                .resourceId(10L)
                .slotId(20L)
                .status("CONFIRMED")
                .build();

        when(bookingRepository.findById(100L)).thenReturn(Optional.of(booking));
        when(bookingRepository.cancelIfConfirmed(eq(100L), eq(1L), any(Instant.class))).thenReturn(0);

        BizException ex = assertThrows(BizException.class, () -> bookingService.cancelBooking(1L, 100L));
        assertEquals(ErrorCode.INVALID_BOOKING_STATE, ex.getErrorCode());
        verify(slotRepository, never()).incrementQuota(anyLong(), anyInt());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void restockSlotDefersRedisUpdateAndPublishesSingleBatchEvent() {
        User admin = User.builder().id(99L).matricNo("ADM001").role("CLUB_ADMIN").clubId(101L).status("ACTIVE").build();
        when(slotRepository.findById(20L)).thenReturn(Optional.of(fullSlot));
        when(resourceRepository.findById(10L)).thenReturn(Optional.of(sampleResource));

        resourceService.restockSlot(20L, 3, new UserPrincipal(admin));

        verify(slotRepository).incrementQuota(20L, 3);
        verify(eventPublisher).publishEvent(new QuotaReleasedEvent(10L, 20L, 3, null));
        verifyNoInteractions(redisTemplate);
    }

    @Test
    void rejoinWaitlistResetsTimestampToPreventQueueJumping() {
        User student = User.builder().id(2L).matricNo("A22EC0002").creditScore(100).build();
        Instant oldTime = Instant.parse("2026-01-01T00:00:00Z");
        WaitlistEntry oldEntry = WaitlistEntry.builder()
                .id(55L)
                .userId(2L)
                .slotId(20L)
                .status("CANCELLED")
                .createdAt(oldTime)
                .build();

        when(userRepository.findById(2L)).thenReturn(Optional.of(student));
        when(slotRepository.findById(20L)).thenReturn(Optional.of(fullSlot));
        when(resourceRepository.findById(10L)).thenReturn(Optional.of(sampleResource));
        when(waitlistRepository.findByUserIdAndSlotId(2L, 20L)).thenReturn(Optional.of(oldEntry));
        when(waitlistRepository.save(any(WaitlistEntry.class))).thenAnswer(inv -> inv.getArgument(0));

        var res = bookingService.joinWaitlist(2L, 20L);

        assertEquals("WAITING", res.status());
        assertTrue(oldEntry.getCreatedAt().isAfter(oldTime));
    }

    @Test
    void promoteWaitlistBatchSkipsIneligibleWaiterAndPromotesNext() {
        User lowCreditUser = User.builder().id(2L).matricNo("A22EC0002").email("u2@graduate.utm.my")
                .fullName("Low Credit").creditScore(30).build();
        User eligibleUser = User.builder().id(3L).matricNo("A22EC0003").email("u3@graduate.utm.my")
                .fullName("Eligible").creditScore(95).build();

        WaitlistEntry first = WaitlistEntry.builder().id(11L).userId(2L).slotId(20L).status("WAITING").build();
        WaitlistEntry second = WaitlistEntry.builder().id(12L).userId(3L).slotId(20L).status("WAITING").build();

        when(resourceRepository.findById(10L)).thenReturn(Optional.of(sampleResource));
        when(slotRepository.findById(20L)).thenReturn(Optional.of(fullSlot));
        when(waitlistRepository.findNextWaitingForUpdate(20L))
                .thenReturn(Optional.of(first))
                .thenReturn(Optional.of(second));
        when(userRepository.findById(2L)).thenReturn(Optional.of(lowCreditUser));
        when(userRepository.findById(3L)).thenReturn(Optional.of(eligibleUser));

        doThrow(new BizException(ErrorCode.CREDIT_SCORE_LOW))
                .doNothing()
                .when(ruleChain).execute(any(BookingContext.class));

        when(slotRepository.decrementQuotaSafely(20L)).thenReturn(1);
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> {
            Booking b = inv.getArgument(0);
            b.setId(999L);
            return b;
        });
        when(outboxRepository.save(any(OutboxEvent.class))).thenAnswer(inv -> inv.getArgument(0));

        var result = waitlistPromotionService.promoteWaitlistBatch(10L, 20L, 1);

        assertEquals("EXPIRED", first.getStatus());
        assertEquals("PROMOTED", second.getStatus());
        assertEquals(0, result.remainingUnpromotedCount());
        assertEquals(1, result.promotedBookings().size());
        assertEquals(3L, result.promotedBookings().get(0).getUserId());
        verify(outboxRepository, times(1)).save(any(OutboxEvent.class));
    }

    @Test
    void onQuotaReleasedSyncsRedisForCancellerPromotedAndRemainingStock() {
        Booking promotedBooking = Booking.builder()
                .id(999L)
                .bookingNo("BK20261212PROMO1")
                .userId(3L)
                .resourceId(10L)
                .slotId(20L)
                .build();

        when(resourceRepository.findById(10L)).thenReturn(Optional.of(sampleResource));
        when(slotRepository.findById(20L))
                .thenReturn(Optional.of(fullSlot))
                .thenReturn(Optional.of(SlotInventory.builder().id(20L).availableQuota(1).build()));
        when(waitlistRepository.findNextWaitingForUpdate(20L))
                .thenReturn(Optional.of(WaitlistEntry.builder().id(12L).userId(3L).slotId(20L).status("WAITING").build()))
                .thenReturn(Optional.empty());
        when(userRepository.findById(3L)).thenReturn(Optional.of(
                User.builder().id(3L).matricNo("A22EC0003").email("u3@graduate.utm.my").fullName("Eligible").creditScore(95).build()
        ));
        when(slotRepository.decrementQuotaSafely(20L)).thenReturn(1);
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> {
            Booking b = inv.getArgument(0);
            b.setId(999L);
            return b;
        });
        when(outboxRepository.save(any(OutboxEvent.class))).thenAnswer(inv -> inv.getArgument(0));

        when(redisTemplate.opsForHash()).thenReturn(hashOps);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(hashOps.get(ResourceService.userBookedRedisKey(20L), "1")).thenReturn("1");
        when(redisTemplate.hasKey(ResourceService.stockRedisKey(20L))).thenReturn(true);

        bookingService.onQuotaReleased(new QuotaReleasedEvent(10L, 20L, 2, 1L));

        verify(hashOps).delete(ResourceService.userBookedRedisKey(20L), "1");
        verify(hashOps).increment(ResourceService.userBookedRedisKey(20L), "3", 1);
        verify(valueOps).increment(ResourceService.stockRedisKey(20L), 1);

        ArgumentCaptor<WaitlistPromotedEvent> eventCaptor = ArgumentCaptor.forClass(WaitlistPromotedEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertEquals(3L, eventCaptor.getValue().userId());
        assertEquals(999L, eventCaptor.getValue().bookingId());
    }

    @Test
    void onQuotaReleasedHydratesRedisWhenStockKeyMissing() {
        when(resourceRepository.findById(10L)).thenReturn(Optional.of(sampleResource));
        when(slotRepository.findById(20L))
                .thenReturn(Optional.of(fullSlot))
                .thenReturn(Optional.of(SlotInventory.builder().id(20L).availableQuota(2).build()));
        when(waitlistRepository.findNextWaitingForUpdate(20L)).thenReturn(Optional.empty());

        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(redisTemplate.hasKey(ResourceService.stockRedisKey(20L))).thenReturn(false);

        bookingService.onQuotaReleased(new QuotaReleasedEvent(10L, 20L, 2, null));

        verify(valueOps).set(ResourceService.stockRedisKey(20L), "2");
        verify(valueOps, never()).increment(anyString(), anyLong());
        verify(eventPublisher, never()).publishEvent(any(WaitlistPromotedEvent.class));
    }
}
