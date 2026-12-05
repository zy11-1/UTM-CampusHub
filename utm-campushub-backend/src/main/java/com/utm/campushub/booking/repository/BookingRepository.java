package com.utm.campushub.booking.repository;

import com.utm.campushub.booking.domain.Booking;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long> {
    List<Booking> findByUserIdOrderByCreatedAtDesc(Long userId);
    List<Booking> findAllByOrderByCreatedAtDesc();
    Optional<Booking> findByQrToken(String qrToken);
    Optional<Booking> findByIdempotencyKey(String idempotencyKey);
    long countByUserIdAndSlotIdAndStatusIn(Long userId, Long slotId, Collection<String> statuses);
}
