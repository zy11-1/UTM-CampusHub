package com.utm.campushub.resource.repository;

import com.utm.campushub.resource.domain.SlotInventory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SlotInventoryRepository extends JpaRepository<SlotInventory, Long> {
    List<SlotInventory> findByResourceIdOrderBySlotDateAscStartTimeAsc(Long resourceId);

    @Modifying
    @Query("UPDATE SlotInventory s SET s.availableQuota = s.availableQuota - 1, s.version = s.version + 1 " +
           "WHERE s.id = :slotId AND s.availableQuota > 0")
    int decrementQuotaSafely(@Param("slotId") Long slotId);

    @Modifying
    @Query("UPDATE SlotInventory s SET s.availableQuota = s.availableQuota + :delta, " +
           "s.totalQuota = CASE WHEN s.availableQuota + :delta > s.totalQuota THEN s.availableQuota + :delta ELSE s.totalQuota END, " +
           "s.version = s.version + 1 WHERE s.id = :slotId")
    int incrementQuota(@Param("slotId") Long slotId, @Param("delta") int delta);
}
