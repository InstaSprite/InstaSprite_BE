package org.olaz.instasprite_be.notification.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class NotificationSendDto {
    private String title;
    private String body;
    private String targetUserId;
}
