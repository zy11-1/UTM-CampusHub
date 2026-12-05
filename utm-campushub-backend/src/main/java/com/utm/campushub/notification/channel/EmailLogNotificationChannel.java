package com.utm.campushub.notification.channel;

import com.utm.campushub.notification.outbox.OutboxEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class EmailLogNotificationChannel implements NotificationChannel {

    @Override
    public String channelName() {
        return "EMAIL_DISPATCHER";
    }

    @Override
    public void dispatch(OutboxEvent event) {
        log.info("[Outbox Email Dispatch] Type={} | Aggregate={} | Payload={}",
                event.getEventType(), event.getAggregateId(), event.getPayload());
    }
}
