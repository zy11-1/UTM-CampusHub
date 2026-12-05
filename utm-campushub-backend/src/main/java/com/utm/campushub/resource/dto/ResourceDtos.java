package com.utm.campushub.resource.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

public class ResourceDtos {

    public record SlotResponse(
            Long id,
            LocalDate slotDate,
            LocalTime startTime,
            LocalTime endTime,
            Integer totalQuota,
            Integer availableQuota
    ) {}

    public record ResourceResponse(
            Long id,
            Long clubId,
            String resourceType,
            String title,
            String location,
            Integer maxPerUser,
            Integer minCredit,
            Map<String, Object> attributes,
            String status,
            List<SlotResponse> slots
    ) {}

    public record CreateResourceRequest(
            @NotBlank String resourceType,
            @NotBlank String title,
            @NotBlank String location,
            @Min(1) Integer maxPerUser,
            @Min(0) Integer minCredit,
            Map<String, Object> attributes,
            @NotNull LocalDate slotDate,
            @NotNull LocalTime startTime,
            @NotNull LocalTime endTime,
            @Min(1) Integer totalQuota
    ) {}
}
