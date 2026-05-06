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
        LocalDateTime createdAt,
        String senderName,
        String senderUsername,
        String senderAvatarUrl
) {
    public static NotificationDto fromEntity(Notification entity) {
        String sName = null;
        String sUsername = null;
        String sAvatarUrl = null;

        if (entity.getSender() != null) {
            sName = entity.getSender().getName();
            sUsername = entity.getSender().getUsername();
            if (entity.getSender().getImage() != null) {
                sAvatarUrl = entity.getSender().getImage().getImageUrl();
            }
        }

        return NotificationDto.builder()
                .id(entity.getId())
                .title(entity.getTitle())
                .body(entity.getBody())
                .type(entity.getType())
                .relatedEntityId(entity.getRelatedEntityId())
                .isRead(entity.isRead())
                .createdAt(entity.getCreatedAt())
                .senderName(sName)
                .senderUsername(sUsername)
                .senderAvatarUrl(sAvatarUrl)
                .build();
    }
}
