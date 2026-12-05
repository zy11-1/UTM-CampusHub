package com.utm.campushub.booking.engine;

import com.utm.campushub.booking.repository.BookingRepository;
import com.utm.campushub.common.exception.BizException;
import com.utm.campushub.common.response.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Order(2)
@RequiredArgsConstructor
public class UserQuotaRuleValidator implements BookingRuleValidator {

    private final BookingRepository bookingRepository;

    @Override
    public void validate(BookingContext context) {
        long activeCount = bookingRepository.countByUserIdAndSlotIdAndStatusIn(
                context.user().getId(),
                context.slot().getId(),
                List.of("CONFIRMED", "CHECKED_IN")
        );
        if (activeCount >= context.resource().getMaxPerUser()) {
            throw new BizException(ErrorCode.USER_LIMIT_EXCEEDED);
        }
    }
}
