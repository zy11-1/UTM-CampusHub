package com.utm.campushub.booking.repository;

import com.utm.campushub.booking.domain.Booking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long> {
    List<Booking> findByUserIdOrderByCreatedAtDesc(Long userId);
    List<Booking> findAllByOrderByCreatedAtDesc();
    List<Booking> findByResourceIdInOrderByCreatedAtDesc(Collection<Long> resourceIds);
    Optional<Booking> findByQrToken(String qrToken);
    Optional<Booking> findByIdempotencyKeyAndUserId(String idempotencyKey, Long userId);
    long countByUserIdAndSlotIdAndStatusIn(Long userId, Long slotId, Collection<String> statuses);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Booking b SET b.status = 'CANCELLED', b.updatedAt = :updatedAt " +
           "WHERE b.id = :bookingId AND b.userId = :userId AND b.status = 'CONFIRMED'")
    int cancelIfConfirmed(@Param("bookingId") Long bookingId,
                          @Param("userId") Long userId,
                          @Param("updatedAt") Instant updatedAt);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Booking b SET b.status = 'CHECKED_IN', b.checkedInAt = :now, b.updatedAt = :now " +
           "WHERE b.id = :bookingId AND b.status = 'CONFIRMED'")
    int checkInIfConfirmed(@Param("bookingId") Long bookingId,
                           @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Booking b SET b.status = 'NO_SHOW', b.updatedAt = :now " +
           "WHERE b.id = :bookingId AND b.status = 'CONFIRMED'")
    int markNoShowIfConfirmed(@Param("bookingId") Long bookingId,
                              @Param("now") Instant now);
}
