package com.utm.campushub.common.config;

import com.utm.campushub.identity.user.User;
import com.utm.campushub.identity.user.UserRepository;
import com.utm.campushub.resource.domain.Resource;
import com.utm.campushub.resource.domain.SlotInventory;
import com.utm.campushub.resource.repository.ResourceRepository;
import com.utm.campushub.resource.repository.SlotInventoryRepository;
import com.utm.campushub.resource.service.ResourceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements ApplicationRunner {

    private final UserRepository userRepository;
    private final ResourceRepository resourceRepository;
    private final SlotInventoryRepository slotRepository;
    private final PasswordEncoder passwordEncoder;
    private final StringRedisTemplate redisTemplate;

    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.count() == 0) {
            userRepository.save(User.builder()
                    .matricNo("A21EC0001")
                    .email("a21ec0001@graduate.utm.my")
                    .fullName("Ahmad Zulkifli (UTM SE)")
                    .passwordHash(passwordEncoder.encode("password123"))
                    .role("STUDENT")
                    .creditScore(100)
                    .build());

            userRepository.save(User.builder()
                    .matricNo("ADM001")
                    .email("sports.admin@utm.my")
                    .fullName("UTM Sports & Club Admin")
                    .passwordHash(passwordEncoder.encode("password123"))
                    .role("CLUB_ADMIN")
                    .clubId(101L)
                    .creditScore(100)
                    .build());

            seedResourceWithSlot("VENUE", "UTM Sports Hall — Badminton Court A", "Azman Hashim Stadium, Skudai",
                    1, 60, Map.of("surface", "Synthetic Pro", "lighting", "LED Tournament"), 4, 4,
                    LocalTime.of(18, 0), LocalTime.of(20, 0));

            seedResourceWithSlot("VENUE", "PSZ Library Discussion Room 04", "Perpustakaan Sultanah Zanariah, L3",
                    1, 70, Map.of("capacity", 8, "whiteboard", true, "hdmiDisplay", true), 2, 0,
                    LocalTime.of(14, 0), LocalTime.of(16, 0));

            seedResourceWithSlot("EQUIPMENT", "Sony A7IV Camera & Gimbal Kit", "UTM Media & Robotics Lab (N28)",
                    1, 80, Map.of("depositRm", 0, "lens", "24-70mm f/2.8 GM"), 3, 2,
                    LocalTime.of(9, 0), LocalTime.of(17, 0));

            seedResourceWithSlot("EVENT", "UTM Tech Career Fair & Mock Interview", "Dewan Sultan Iskandar (DSI)",
                    1, 60, Map.of("organizer", "UTM CompSoc", "meritPoints", 15), 50, 12,
                    LocalTime.of(10, 0), LocalTime.of(15, 0));

            log.info("Seeded default UTM CampusHub users and resources.");
        }

        // Sync Redis stock counters from PostgreSQL on startup
        slotRepository.findAll().forEach(slot ->
                redisTemplate.opsForValue().setIfAbsent(
                        ResourceService.stockRedisKey(slot.getId()),
                        String.valueOf(slot.getAvailableQuota())
                )
        );
    }

    private void seedResourceWithSlot(String type, String title, String location, int maxPerUser, int minCredit,
                                      Map<String, Object> attrs, int totalQuota, int availableQuota,
                                      LocalTime start, LocalTime end) {
        Resource res = resourceRepository.save(Resource.builder()
                .clubId(101L)
                .resourceType(type)
                .title(title)
                .location(location)
                .maxPerUser(maxPerUser)
                .minCredit(minCredit)
                .attributes(attrs)
                .status("ACTIVE")
                .build());

        SlotInventory slot = slotRepository.save(SlotInventory.builder()
                .resourceId(res.getId())
                .slotDate(LocalDate.now().plusDays(1))
                .startTime(start)
                .endTime(end)
                .totalQuota(totalQuota)
                .availableQuota(availableQuota)
                .build());

        redisTemplate.opsForValue().set(ResourceService.stockRedisKey(slot.getId()), String.valueOf(availableQuota));
    }
}
