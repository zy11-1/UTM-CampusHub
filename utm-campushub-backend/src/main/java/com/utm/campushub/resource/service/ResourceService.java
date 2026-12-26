package com.utm.campushub.resource.service;

import com.utm.campushub.booking.event.BookingEvents.QuotaReleasedEvent;
import com.utm.campushub.common.exception.BizException;
import com.utm.campushub.common.response.ErrorCode;
import com.utm.campushub.identity.security.UserPrincipal;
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
import java.util.Map;
import java.util.stream.Collectors;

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

        if (resources.isEmpty()) {
            return List.of();
        }

        List<Long> resourceIds = resources.stream().map(Resource::getId).toList();
        Map<Long, List<SlotResponse>> slotsByResourceId = slotRepository
                .findByResourceIdInOrderBySlotDateAscStartTimeAsc(resourceIds)
                .stream()
                .collect(Collectors.groupingBy(
                        SlotInventory::getResourceId,
                        Collectors.mapping(this::toSlotResponse, Collectors.toList())
                ));

        return resources.stream()
                .map(r -> toResourceResponse(r, slotsByResourceId.getOrDefault(r.getId(), List.of())))
                .toList();
    }

    @Transactional
    public ResourceResponse createResourceWithSlot(CreateResourceRequest req, Long clubId) {
        if (!req.endTime().isAfter(req.startTime())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "End time must be after start time");
        }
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
    public SlotResponse restockSlot(Long slotId, int delta, UserPrincipal principal) {
        if (delta <= 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "Restock delta must be positive");
        }
        SlotInventory slot = slotRepository.findById(slotId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "Slot not found"));

        Resource resource = resourceRepository.findById(slot.getResourceId())
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "Resource not found"));
        verifyResourceAccess(principal, resource);

        slotRepository.incrementQuota(slotId, delta);

        // Publish quota release event so waitlist promotion and Redis sync run after DB commit
        eventPublisher.publishEvent(new QuotaReleasedEvent(slot.getResourceId(), slotId, delta, null));

        SlotInventory refreshed = slotRepository.findById(slotId).orElseThrow();
        return toSlotResponse(refreshed);
    }

    private void verifyResourceAccess(UserPrincipal principal, Resource resource) {
        if ("SUPER_ADMIN".equalsIgnoreCase(principal.getRole())) {
            return;
        }
        if (principal.getClubId() == null || !principal.getClubId().equals(resource.getClubId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "You cannot manage this resource");
        }
    }

    public ResourceResponse toResourceResponse(Resource r) {
        List<SlotResponse> slots = slotRepository.findByResourceIdOrderBySlotDateAscStartTimeAsc(r.getId())
                .stream()
                .map(this::toSlotResponse)
                .toList();
        return toResourceResponse(r, slots);
    }

    private ResourceResponse toResourceResponse(Resource r, List<SlotResponse> slots) {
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
