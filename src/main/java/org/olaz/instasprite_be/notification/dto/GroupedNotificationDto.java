package org.olaz.instasprite_be.notification.dto;

import lombok.Builder;
import org.olaz.instasprite_be.notification.entity.NotificationType;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Builder
public record GroupedNotificationDto(
        UUID id,
        String groupKey,
        NotificationType type,
        String relatedEntityId,
        int actorCount,
        boolean isRead,
        LocalDateTime updatedAt,
        List<ActorSummary> recentActors,
        String title,
        String body
) {
    @Builder
    public record ActorSummary(
            String name,
            String username,
            String avatarUrl
    ) {}
}
