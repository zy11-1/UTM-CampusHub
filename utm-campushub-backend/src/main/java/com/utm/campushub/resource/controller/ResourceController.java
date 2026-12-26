package com.utm.campushub.resource.controller;

import com.utm.campushub.common.response.ApiResponse;
import com.utm.campushub.identity.security.UserPrincipal;
import com.utm.campushub.resource.dto.ResourceDtos.*;
import com.utm.campushub.resource.service.ResourceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/resources")
@RequiredArgsConstructor
public class ResourceController {

    private final ResourceService resourceService;

    @GetMapping
    public ApiResponse<List<ResourceResponse>> listResources(
            @RequestParam(value = "type", required = false) String type) {
        return ApiResponse.ok(resourceService.listActiveResources(type));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('CLUB_ADMIN', 'SUPER_ADMIN')")
    public ApiResponse<ResourceResponse> createResource(
            @Valid @RequestBody CreateResourceRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok("Resource published", resourceService.createResourceWithSlot(request, principal.getClubId()));
    }

    @PostMapping("/slots/{slotId}/restock")
    @PreAuthorize("hasAnyRole('CLUB_ADMIN', 'SUPER_ADMIN')")
    public ApiResponse<SlotResponse> restockSlot(
            @PathVariable Long slotId,
            @RequestParam(defaultValue = "1") int delta,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok("Slot quota updated", resourceService.restockSlot(slotId, delta, principal));
    }
}
