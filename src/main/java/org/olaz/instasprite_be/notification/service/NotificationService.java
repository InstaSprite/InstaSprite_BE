package org.olaz.instasprite_be.notification.service;

import lombok.RequiredArgsConstructor;
import org.olaz.instasprite_be.member.entity.Member;
import org.olaz.instasprite_be.member.repository.MemberRepository;
import org.olaz.instasprite_be.notification.dto.NotificationDto;
import org.olaz.instasprite_be.notification.entity.Notification;
import org.olaz.instasprite_be.notification.entity.NotificationType;
import org.olaz.instasprite_be.notification.repository.NotificationRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final MemberRepository memberRepository;

    @Transactional
    public void saveNotification(Long recipientId, Long senderId, String title, String body, NotificationType type, String relatedEntityId) {
        memberRepository.findById(recipientId).ifPresent(recipient -> {
            Member sender = null;
            if (senderId != null) {
                sender = memberRepository.findById(senderId).orElse(null);
            }
            
            Notification notification = Notification.builder()
                    .recipient(recipient)
                    .sender(sender)
                    .title(title)
                    .body(body)
                    .type(type)
                    .relatedEntityId(relatedEntityId)
                    .build();
            notificationRepository.save(notification);
        });
    }

    @Transactional(readOnly = true)
    public Page<NotificationDto> getNotifications(Long recipientId, Pageable pageable) {
        return notificationRepository.findAllByRecipientIdOrderByCreatedAtDesc(recipientId, pageable)
                .map(NotificationDto::fromEntity);
    }

    @Transactional
    public void markAsRead(UUID notificationId, Long recipientId) {
        notificationRepository.markAsRead(notificationId, recipientId);
    }
}
