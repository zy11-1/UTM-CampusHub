package com.utm.campushub.booking.engine;

import com.utm.campushub.identity.user.User;
import com.utm.campushub.resource.domain.Resource;
import com.utm.campushub.resource.domain.SlotInventory;

public record BookingContext(
        User user,
        Resource resource,
        SlotInventory slot
) {}
