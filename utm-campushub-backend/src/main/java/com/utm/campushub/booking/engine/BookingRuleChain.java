package com.utm.campushub.booking.engine;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class BookingRuleChain {

    private final List<BookingRuleValidator> validators;

    public void execute(BookingContext context) {
        for (BookingRuleValidator validator : validators) {
            validator.validate(context);
        }
    }
}
