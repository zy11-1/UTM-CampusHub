package com.utm.campushub.booking.engine;

import com.utm.campushub.common.exception.BizException;
import com.utm.campushub.common.response.ErrorCode;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(1)
public class CreditScoreRuleValidator implements BookingRuleValidator {

    @Override
    public void validate(BookingContext context) {
        int currentCredit = context.user().getCreditScore();
        int requiredCredit = context.resource().getMinCredit();
        if (currentCredit < requiredCredit) {
            throw new BizException(ErrorCode.CREDIT_SCORE_LOW,
                    "Credit score (" + currentCredit + ") is below required threshold (" + requiredCredit + ")");
        }
    }
}
