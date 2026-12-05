package com.utm.campushub.credit.controller;

import com.utm.campushub.common.response.ApiResponse;
import com.utm.campushub.credit.domain.CreditLog;
import com.utm.campushub.credit.repository.CreditLogRepository;
import com.utm.campushub.identity.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/credits")
@RequiredArgsConstructor
public class CreditController {

    private final CreditLogRepository creditLogRepository;

    @GetMapping("/my")
    public ApiResponse<List<CreditLog>> myCreditLogs(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(creditLogRepository.findByUserIdOrderByCreatedAtDesc(principal.getId()));
    }
}
