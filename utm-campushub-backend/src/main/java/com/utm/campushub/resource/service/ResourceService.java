package com.utm.campushub.resource.service;

import com.utm.campushub.booking.event.BookingEvents.QuotaReleasedEvent;
import com.utm.campushub.common.exception.BizException;
import com.utm.campushub.common.response.ErrorCode;
import com.utm.campushub.resource.domain.Resource;
import com.utm.campushub.resource.domain.SlotInventory;
import com.utm.campushub.resource.dto.ResourceDtos.*;
import com.utm.campushub.resource.repository.ResourceRepository;
import com.utm.campushub.resource.repository.SlotInventoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ResourceService {

    private final ResourceRepository resourceRepository;
    private final SlotInventoryRepository slotRepository;
    private final StringRedisTemplate redisTemplate;
    private final ApplicationEventPublisher eventPublisher;

    public static String stockRedisKey(Long slotId) {
        return "campushub:stock:" + slotId;
    }

    public static String userBookedRedisKey(Long slotId) {
        return "campushub:user_booked:" + slotId;
    }

    public List<ResourceResponse> listActiveResources(String type) {
        List<Resource> resources = (type == null || type.isBlank() || "ALL".equalsIgnoreCase(type))
                ? resourceRepository.findByStatusOrderByIdDesc("ACTIVE")
                : resourceRepository.findByResourceTypeAndStatusOrderByIdDesc(type.toUpperCase(), "ACTIVE");

        return resources.stream().map(this::toResourceResponse).toList();
    }

    @Transactional
    public ResourceResponse createResourceWithSlot(CreateResourceRequest req, Long clubId) {
        Resource resource = Resource.builder()
                .clubId(clubId)
                .resourceType(req.resourceType().toUpperCase())
                .title(req.title().trim())
                .location(req.location().trim())
                .maxPerUser(req.maxPerUser() != null ? req.maxPerUser() : 1)
                .minCredit(req.minCredit() != null ? req.minCredit() : 60)
                .attributes(req.attributes() != null ? req.attributes() : new HashMap<>())
                .status("ACTIVE")
                .build();
        resourceRepository.save(resource);

        SlotInventory slot = SlotInventory.builder()
                .resourceId(resource.getId())
                .slotDate(req.slotDate())
                .startTime(req.startTime())
                .endTime(req.endTime())
                .totalQuota(req.totalQuota())
                .availableQuota(req.totalQuota())
                .build();
        slotRepository.save(slot);

        // Pre-warm Redis stock counter
        redisTemplate.opsForValue().set(stockRedisKey(slot.getId()), String.valueOf(slot.getAvailableQuota()));

        return toResourceResponse(resource);
    }

    @Transactional
    public SlotResponse restockSlot(Long slotId, int delta) {
        if (delta <= 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "Restock delta must be positive");
        }
        SlotInventory slot = slotRepository.findById(slotId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "Slot not found"));

        slotRepository.incrementQuota(slotId, delta);
        redisTemplate.opsForValue().increment(stockRedisKey(slotId), delta);

        // Publish quota release event so FIFO waitlist entries get promoted automatically
        for (int i = 0; i < delta; i++) {
            eventPublisher.publishEvent(new QuotaReleasedEvent(slot.getResourceId(), slotId));
        }

        SlotInventory refreshed = slotRepository.findById(slotId).orElseThrow();
        return toSlotResponse(refreshed);
    }

    public ResourceResponse toResourceResponse(Resource r) {
        List<SlotResponse> slots = slotRepository.findByResourceIdOrderBySlotDateAscStartTimeAsc(r.getId())
                .stream()
                .map(this::toSlotResponse)
                .toList();
        return new ResourceResponse(
                r.getId(), r.getClubId(), r.getResourceType(), r.getTitle(),
                r.getLocation(), r.getMaxPerUser(), r.getMinCredit(),
                r.getAttributes(), r.getStatus(), slots
        );
    }

    public SlotResponse toSlotResponse(SlotInventory s) {
        return new SlotResponse(
                s.getId(), s.getSlotDate(), s.getStartTime(), s.getEndTime(),
                s.getTotalQuota(), s.getAvailableQuota()
        );
    }
}
