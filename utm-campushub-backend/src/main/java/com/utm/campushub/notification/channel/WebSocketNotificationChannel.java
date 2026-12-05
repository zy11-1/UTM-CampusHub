package com.utm.campushub.notification.channel;

import com.utm.campushub.notification.outbox.OutboxEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class WebSocketNotificationChannel implements NotificationChannel {

    private final SimpMessagingTemplate messagingTemplate;

    @Override
    public String channelName() {
        return "WEBSOCKET";
    }

    @Override
    public void dispatch(OutboxEvent event) {
        Object userId = event.getPayload().get("userId");
        if (userId != null) {
            messagingTemplate.convertAndSend("/topic/notifications/" + userId, event.getPayload());
        }
    }
}
