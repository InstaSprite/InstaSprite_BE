package org.olaz.instasprite_be.notification.dto;

import lombok.Builder;
import org.olaz.instasprite_be.notification.entity.Notification;
import org.olaz.instasprite_be.notification.entity.NotificationType;

import java.time.LocalDateTime;
import java.util.UUID;

@Builder
public record NotificationDto(
        UUID id,
        String title,
        String body,
        NotificationType type,
        String relatedEntityId,
        boolean isRead,
        LocalDateTime createdAt
) {
    public static NotificationDto fromEntity(Notification entity) {
        return NotificationDto.builder()
                .id(entity.getId())
                .title(entity.getTitle())
                .body(entity.getBody())
                .type(entity.getType())
                .relatedEntityId(entity.getRelatedEntityId())
                .isRead(entity.isRead())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
