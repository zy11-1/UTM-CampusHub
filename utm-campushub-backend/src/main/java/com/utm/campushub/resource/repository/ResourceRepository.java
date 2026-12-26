package com.utm.campushub.resource.repository;

import com.utm.campushub.resource.domain.Resource;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ResourceRepository extends JpaRepository<Resource, Long> {
    List<Resource> findByStatusOrderByIdDesc(String status);
    List<Resource> findByResourceTypeAndStatusOrderByIdDesc(String resourceType, String status);
    List<Resource> findByClubId(Long clubId);
}
