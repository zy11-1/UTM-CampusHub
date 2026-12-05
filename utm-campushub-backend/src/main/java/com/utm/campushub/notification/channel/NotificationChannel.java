package com.utm.campushub.notification.channel;

import com.utm.campushub.notification.outbox.OutboxEvent;

public interface NotificationChannel {
    String channelName();
    void dispatch(OutboxEvent event);
}
