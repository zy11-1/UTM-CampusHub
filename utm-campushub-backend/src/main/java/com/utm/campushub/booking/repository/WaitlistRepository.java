package com.utm.campushub.booking.repository;

import com.utm.campushub.booking.domain.WaitlistEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WaitlistRepository extends JpaRepository<WaitlistEntry, Long> {
    List<WaitlistEntry> findByUserIdOrderByCreatedAtDesc(Long userId);
    Optional<WaitlistEntry> findByUserIdAndSlotId(Long userId, Long slotId);
    Optional<WaitlistEntry> findFirstBySlotIdAndStatusOrderByCreatedAtAsc(Long slotId, String status);
    long countBySlotIdAndStatus(Long slotId, String status);
}
