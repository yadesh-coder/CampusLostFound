package com.campus.lostfound.dto;

import java.time.LocalDateTime;

/**
 * Privacy-safe recent activity event derived strictly from existing Oracle timestamps.
 * Never includes password hashes, email addresses, or phone numbers.
 */
public record AdminActivityItemResponse(
        String eventType,
        Long entityId,
        String description,
        String actorUsername,
        String actorName,
        LocalDateTime timestamp
) {
}
