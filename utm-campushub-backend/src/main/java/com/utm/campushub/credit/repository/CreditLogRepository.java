package com.utm.campushub.credit.repository;

import com.utm.campushub.credit.domain.CreditLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CreditLogRepository extends JpaRepository<CreditLog, Long> {
    List<CreditLog> findByUserIdOrderByCreatedAtDesc(Long userId);
}
