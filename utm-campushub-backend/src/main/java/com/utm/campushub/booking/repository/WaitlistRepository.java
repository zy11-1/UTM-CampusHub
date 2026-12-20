package com.utm.campushub.booking.repository;

import com.utm.campushub.booking.domain.WaitlistEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface WaitlistRepository extends JpaRepository<WaitlistEntry, Long> {
    List<WaitlistEntry> findByUserIdOrderByCreatedAtDesc(Long userId);
    Optional<WaitlistEntry> findByUserIdAndSlotId(Long userId, Long slotId);
    Optional<WaitlistEntry> findFirstBySlotIdAndStatusOrderByCreatedAtAsc(Long slotId, String status);

    @Query(value = """
            SELECT * FROM waitlist_entries
            WHERE slot_id = :slotId AND status = 'WAITING'
            ORDER BY created_at ASC, id ASC
            LIMIT 1
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    Optional<WaitlistEntry> findNextWaitingForUpdate(@Param("slotId") Long slotId);

    long countBySlotIdAndStatus(Long slotId, String status);
}
