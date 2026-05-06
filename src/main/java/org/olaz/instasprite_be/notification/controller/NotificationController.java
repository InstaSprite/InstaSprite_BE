package org.olaz.instasprite_be.notification.controller;

import lombok.RequiredArgsConstructor;
import org.olaz.instasprite_be.global.result.ResultCode;
import org.olaz.instasprite_be.global.result.ResultResponse;
import org.olaz.instasprite_be.notification.dto.NotificationDto;
import org.olaz.instasprite_be.notification.service.NotificationService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import org.olaz.instasprite_be.global.util.AuthUtil;

@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;
    private final AuthUtil authUtil;

    @GetMapping
    public ResponseEntity<ResultResponse> getNotifications(
            @PageableDefault(size = 20) Pageable pageable) {
        
        Long currentUserId = authUtil.getLoginMemberId();
        Page<NotificationDto> notifications = notificationService.getNotifications(currentUserId, pageable);
        return ResponseEntity.ok(ResultResponse.of(ResultCode.GET_NOTIFICATIONS_SUCCESS, notifications));
    }

    @PutMapping("/{notificationId}/read")
    public ResponseEntity<ResultResponse> markAsRead(
            @PathVariable UUID notificationId) {
        
        Long currentUserId = authUtil.getLoginMemberId();
        notificationService.markAsRead(notificationId, currentUserId);
        return ResponseEntity.ok(ResultResponse.of(ResultCode.MARK_NOTIFICATION_READ_SUCCESS));
    }
}
