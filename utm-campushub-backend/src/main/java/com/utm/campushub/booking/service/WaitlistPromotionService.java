package com.utm.campushub.booking.service;

import com.utm.campushub.booking.domain.Booking;
import com.utm.campushub.booking.domain.WaitlistEntry;
import com.utm.campushub.booking.engine.BookingContext;
import com.utm.campushub.booking.engine.BookingRuleChain;
import com.utm.campushub.booking.repository.WaitlistRepository;
import com.utm.campushub.common.exception.BizException;
import com.utm.campushub.identity.user.User;
import com.utm.campushub.identity.user.UserRepository;
import com.utm.campushub.resource.domain.Resource;
import com.utm.campushub.resource.domain.SlotInventory;
import com.utm.campushub.resource.repository.ResourceRepository;
import com.utm.campushub.resource.repository.SlotInventoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Executes FIFO waitlist promotion inside an isolated database transaction
 * using row-level locking (FOR UPDATE SKIP LOCKED) to prevent duplicate promotions.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WaitlistPromotionService {

    private final WaitlistRepository waitlistRepository;
    private final UserRepository userRepository;
    private final ResourceRepository resourceRepository;
    private final SlotInventoryRepository slotRepository;
    private final BookingRuleChain ruleChain;
    private final BookingPersistenceHelper persistenceHelper;

    public record PromotionBatchResult(
            int remainingUnpromotedCount,
            int latestAvailableQuota,
            List<Booking> promotedBookings
    ) {}

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public PromotionBatchResult promoteWaitlistBatch(Long resourceId, Long slotId, int releasedCount) {
        if (releasedCount <= 0) {
            return new PromotionBatchResult(0, 0, List.of());
        }

        Resource resource = resourceRepository.findById(resourceId).orElse(null);
        SlotInventory slot = slotRepository.findById(slotId).orElse(null);
        if (resource == null || slot == null) {
            return new PromotionBatchResult(0, 0, List.of());
        }

        List<Booking> promotedBookings = new ArrayList<>();
        int remainingUnpromoted = 0;

        for (int i = 0; i < releasedCount; i++) {
            Optional<Booking> promoted = promoteNextEligible(resource, slot);
            if (promoted.isPresent()) {
                promotedBookings.add(promoted.get());
            } else {
                remainingUnpromoted++;
            }
        }

        int latestQuota = remainingUnpromoted > 0
                ? slotRepository.findById(slotId).map(SlotInventory::getAvailableQuota).orElse(0)
                : 0;

        return new PromotionBatchResult(remainingUnpromoted, latestQuota, promotedBookings);
    }

    private Optional<Booking> promoteNextEligible(Resource resource, SlotInventory slot) {
        while (true) {
            Optional<WaitlistEntry> nextOpt = waitlistRepository.findNextWaitingForUpdate(slot.getId());
            if (nextOpt.isEmpty()) {
                return Optional.empty();
            }

            WaitlistEntry entry = nextOpt.get();
            User waiter = userRepository.findById(entry.getUserId()).orElse(null);
            if (waiter == null) {
                entry.setStatus("EXPIRED");
                waitlistRepository.save(entry);
                continue;
            }

            // Re-validate credit score and per-user quota; expire ineligible entries so the queue advances.
            try {
                ruleChain.execute(new BookingContext(waiter, resource, slot));
            } catch (BizException ex) {
                log.warn("Skipping waitlist entry {} for user {} due to rule failure: {}",
                        entry.getId(), waiter.getId(), ex.getErrorCode());
                entry.setStatus("EXPIRED");
                waitlistRepository.save(entry);
                continue;
            }

            int updated = slotRepository.decrementQuotaSafely(slot.getId());
            if (updated == 0) {
                return Optional.empty();
            }

            entry.setStatus("PROMOTED");
            waitlistRepository.save(entry);

            Booking promoted = persistenceHelper.persistBookingAndOutbox(
                    waiter,
                    resource,
                    slot,
                    "WL-" + entry.getId() + "-" + UUID.randomUUID(),
                    "WAITLIST_PROMOTED"
            );
            log.info("Waitlist entry {} auto-promoted to booking {}", entry.getId(), promoted.getBookingNo());
            return Optional.of(promoted);
        }
    }
}
