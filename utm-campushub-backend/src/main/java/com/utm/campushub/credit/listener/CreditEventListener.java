package com.utm.campushub.credit.listener;

import com.utm.campushub.booking.event.BookingEvents.BookingCheckedInEvent;
import com.utm.campushub.booking.event.BookingEvents.BookingNoShowEvent;
import com.utm.campushub.credit.domain.CreditLog;
import com.utm.campushub.credit.repository.CreditLogRepository;
import com.utm.campushub.identity.user.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class CreditEventListener {

    private final UserRepository userRepository;
    private final CreditLogRepository creditLogRepository;

    @EventListener
    @Transactional
    public void onCheckedIn(BookingCheckedInEvent event) {
        adjustCredit(event.userId(), event.bookingId(), +2, "On-time check-in for " + event.bookingNo());
    }

    @EventListener
    @Transactional
    public void onNoShow(BookingNoShowEvent event) {
        adjustCredit(event.userId(), event.bookingId(), -15, "No-show penalty for " + event.bookingNo());
    }

    private void adjustCredit(Long userId, Long bookingId, int delta, String reason) {
        userRepository.findById(userId).ifPresent(user -> {
            int nextScore = Math.max(0, Math.min(100, user.getCreditScore() + delta));
            user.setCreditScore(nextScore);
            userRepository.save(user);

            creditLogRepository.save(CreditLog.builder()
                    .userId(userId)
                    .bookingId(bookingId)
                    .delta(delta)
                    .balanceAfter(nextScore)
                    .reason(reason)
                    .build());
            log.info("Updated user {} credit score by {} -> {}", userId, delta, nextScore);
        });
    }
}
