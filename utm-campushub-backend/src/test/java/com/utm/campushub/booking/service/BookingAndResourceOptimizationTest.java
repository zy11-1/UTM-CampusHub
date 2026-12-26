package com.utm.campushub.booking.service;

import com.utm.campushub.booking.domain.Booking;
import com.utm.campushub.booking.dto.BookingDtos.BookingResponse;
import com.utm.campushub.booking.engine.BookingRuleChain;
import com.utm.campushub.booking.repository.BookingRepository;
import com.utm.campushub.booking.repository.WaitlistRepository;
import com.utm.campushub.common.exception.BizException;
import com.utm.campushub.common.response.ErrorCode;
import com.utm.campushub.identity.security.UserPrincipal;
import com.utm.campushub.identity.user.User;
import com.utm.campushub.identity.user.UserRepository;
import com.utm.campushub.resource.domain.Resource;
import com.utm.campushub.resource.domain.SlotInventory;
import com.utm.campushub.resource.dto.ResourceDtos.CreateResourceRequest;
import com.utm.campushub.resource.dto.ResourceDtos.ResourceResponse;
import com.utm.campushub.resource.repository.ResourceRepository;
import com.utm.campushub.resource.repository.SlotInventoryRepository;
import com.utm.campushub.resource.service.ResourceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookingAndResourceOptimizationTest {

    @Mock private BookingRepository bookingRepository;
    @Mock private WaitlistRepository waitlistRepository;
    @Mock private SlotInventoryRepository slotRepository;
    @Mock private ResourceRepository resourceRepository;
    @Mock private UserRepository userRepository;
    @Mock private BookingPersistenceHelper persistenceHelper;
    @Mock private WaitlistPromotionService waitlistPromotionService;
    @Mock private BookingRuleChain ruleChain;
    @Mock private StringRedisTemplate redisTemplate;
    @Mock private DefaultRedisScript<Long> deductStockScript;
    @Mock private ApplicationEventPublisher eventPublisher;

    private BookingService bookingService;
    private ResourceService resourceService;

    @BeforeEach
    void setUp() {
        bookingService = new BookingService(
                bookingRepository, waitlistRepository, slotRepository, resourceRepository, userRepository,
                persistenceHelper, waitlistPromotionService, ruleChain, redisTemplate, deductStockScript, eventPublisher
        );
        resourceService = new ResourceService(resourceRepository, slotRepository, redisTemplate, eventPublisher);
    }

    @Test
    void listActiveResourcesBatchLoadsSlotsWithoutNPlusOne() {
        Resource r1 = Resource.builder().id(1L).clubId(10L).resourceType("VENUE").title("Court 1").location("Hall").maxPerUser(1).minCredit(60).status("ACTIVE").build();
        Resource r2 = Resource.builder().id(2L).clubId(10L).resourceType("VENUE").title("Court 2").location("Hall").maxPerUser(1).minCredit(60).status("ACTIVE").build();
        SlotInventory s1 = SlotInventory.builder().id(11L).resourceId(1L).slotDate(LocalDate.now().plusDays(1)).startTime(LocalTime.of(9, 0)).endTime(LocalTime.of(10, 0)).totalQuota(2).availableQuota(2).build();
        SlotInventory s2 = SlotInventory.builder().id(22L).resourceId(2L).slotDate(LocalDate.now().plusDays(1)).startTime(LocalTime.of(10, 0)).endTime(LocalTime.of(11, 0)).totalQuota(4).availableQuota(3).build();

        when(resourceRepository.findByStatusOrderByIdDesc("ACTIVE")).thenReturn(List.of(r1, r2));
        when(slotRepository.findByResourceIdInOrderBySlotDateAscStartTimeAsc(List.of(1L, 2L))).thenReturn(List.of(s1, s2));

        List<ResourceResponse> responses = resourceService.listActiveResources("ALL");

        assertEquals(2, responses.size());
        assertEquals(1, responses.get(0).slots().size());
        assertEquals(11L, responses.get(0).slots().get(0).id());
        assertEquals(22L, responses.get(1).slots().get(0).id());
        verify(slotRepository, times(1)).findByResourceIdInOrderBySlotDateAscStartTimeAsc(List.of(1L, 2L));
        verify(slotRepository, never()).findByResourceIdOrderBySlotDateAscStartTimeAsc(anyLong());
    }

    @Test
    void createResourceRejectsInvalidTimeRange() {
        CreateResourceRequest invalidReq = new CreateResourceRequest(
                "VENUE", "Badminton Court", "Sports Hall", 1, 60, Map.of(),
                LocalDate.now().plusDays(1), LocalTime.of(16, 0), LocalTime.of(14, 0), 4
        );

        BizException ex = assertThrows(BizException.class, () -> resourceService.createResourceWithSlot(invalidReq, 1L));
        assertEquals(ErrorCode.BAD_REQUEST, ex.getErrorCode());
        verify(resourceRepository, never()).save(any());
    }

    @Test
    void listUserBookingsBatchLoadsRelatedEntities() {
        Booking b1 = Booking.builder().id(100L).bookingNo("BK1").userId(5L).resourceId(1L).slotId(11L).status("CONFIRMED").qrToken("QR-1").createdAt(Instant.now()).build();
        Booking b2 = Booking.builder().id(101L).bookingNo("BK2").userId(5L).resourceId(2L).slotId(22L).status("CHECKED_IN").qrToken("QR-2").createdAt(Instant.now()).build();

        User user = User.builder().id(5L).matricNo("A21EC0001").build();
        Resource r1 = Resource.builder().id(1L).title("Court 1").location("Hall").build();
        Resource r2 = Resource.builder().id(2L).title("Court 2").location("Hall").build();
        SlotInventory s1 = SlotInventory.builder().id(11L).slotDate(LocalDate.now()).startTime(LocalTime.of(9, 0)).endTime(LocalTime.of(10, 0)).build();
        SlotInventory s2 = SlotInventory.builder().id(22L).slotDate(LocalDate.now()).startTime(LocalTime.of(10, 0)).endTime(LocalTime.of(11, 0)).build();

        when(bookingRepository.findByUserIdOrderByCreatedAtDesc(5L)).thenReturn(List.of(b1, b2));
        when(userRepository.findAllById(anyIterable())).thenReturn(List.of(user));
        when(resourceRepository.findAllById(anyIterable())).thenReturn(List.of(r1, r2));
        when(slotRepository.findAllById(anyIterable())).thenReturn(List.of(s1, s2));

        List<BookingResponse> result = bookingService.listUserBookings(5L);

        assertEquals(2, result.size());
        assertEquals("A21EC0001", result.get(0).userMatricNo());
        assertEquals("Court 2", result.get(1).resourceTitle());
        verify(userRepository, times(1)).findAllById(anyIterable());
        verify(userRepository, never()).findById(anyLong());
        verify(resourceRepository, never()).findById(anyLong());
        verify(slotRepository, never()).findById(anyLong());
    }

    @Test
    void checkInFailsWhenConcurrentTransitionAlreadyChangedStatus() {
        User admin = User.builder().id(99L).matricNo("ADM001").role("CLUB_ADMIN").clubId(101L).status("ACTIVE").build();
        UserPrincipal principal = new UserPrincipal(admin);
        Resource res = Resource.builder().id(1L).clubId(101L).title("Court 1").build();
        Booking booking = Booking.builder().id(100L).bookingNo("BK1").userId(5L).resourceId(1L).slotId(11L).status("CONFIRMED").qrToken("QR-1").build();
        when(bookingRepository.findByQrToken("QR-1")).thenReturn(Optional.of(booking));
        when(resourceRepository.findById(1L)).thenReturn(Optional.of(res));
        when(bookingRepository.checkInIfConfirmed(eq(100L), any(Instant.class))).thenReturn(0);

        BizException ex = assertThrows(BizException.class, () -> bookingService.checkInByQr("QR-1", principal));
        assertEquals(ErrorCode.INVALID_BOOKING_STATE, ex.getErrorCode());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void checkInRejectsClubAdminFromDifferentClub() {
        User otherAdmin = User.builder().id(98L).matricNo("ADM002").role("CLUB_ADMIN").clubId(202L).status("ACTIVE").build();
        UserPrincipal principal = new UserPrincipal(otherAdmin);
        Resource res = Resource.builder().id(1L).clubId(101L).title("Court 1").build();
        Booking booking = Booking.builder().id(100L).bookingNo("BK1").userId(5L).resourceId(1L).slotId(11L).status("CONFIRMED").qrToken("QR-1").build();
        when(bookingRepository.findByQrToken("QR-1")).thenReturn(Optional.of(booking));
        when(resourceRepository.findById(1L)).thenReturn(Optional.of(res));

        BizException ex = assertThrows(BizException.class, () -> bookingService.checkInByQr("QR-1", principal));
        assertEquals(ErrorCode.FORBIDDEN, ex.getErrorCode());
        verify(bookingRepository, never()).checkInIfConfirmed(anyLong(), any());
    }
}
