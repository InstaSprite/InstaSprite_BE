package org.olaz.instasprite_be.notification.service;

import lombok.RequiredArgsConstructor;
import org.olaz.instasprite_be.member.entity.Member;
import org.olaz.instasprite_be.member.repository.MemberRepository;
import org.olaz.instasprite_be.notification.dto.GroupedNotificationDto;
import org.olaz.instasprite_be.notification.dto.NotificationDto;
import org.olaz.instasprite_be.notification.entity.Notification;
import org.olaz.instasprite_be.notification.entity.NotificationGroup;
import org.olaz.instasprite_be.notification.entity.NotificationType;
import org.olaz.instasprite_be.notification.repository.NotificationGroupRepository;
import org.olaz.instasprite_be.notification.repository.NotificationRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final NotificationGroupRepository notificationGroupRepository;
    private final MemberRepository memberRepository;

    @Transactional
    public void saveNotification(Long recipientId, Long senderId, String title, String body, NotificationType type, String relatedEntityId) {
        memberRepository.findById(recipientId).ifPresent(recipient -> {
            Member sender = null;
            if (senderId != null) {
                sender = memberRepository.findById(senderId).orElse(null);
            }
            
            // 1. Save original notification audit row
            Notification notification = Notification.builder()
                    .recipient(recipient)
                    .sender(sender)
                    .title(title)
                    .body(body)
                    .type(type)
                    .relatedEntityId(relatedEntityId)
                    .build();
            notificationRepository.save(notification);

            // 2. Upsert aggregated group row
            upsertGroup(recipient, senderId, title, body, type, relatedEntityId);
        });
    }

    private void upsertGroup(Member recipient, Long senderId, String title, String body, NotificationType type, String relatedEntityId) {
        boolean isGroupable = type == NotificationType.LIKE || type == NotificationType.FOLLOW || type == NotificationType.COMMENT;
        
        // If not groupable or no sender, just use a random UUID as the relatedEntityId so it never merges
        String groupEntityId = (isGroupable && relatedEntityId != null) ? relatedEntityId : UUID.randomUUID().toString();
        
        NotificationGroup group = notificationGroupRepository
                .findByRecipientIdAndTypeAndRelatedEntityId(recipient.getId(), type, groupEntityId)
                .orElseGet(() -> NotificationGroup.builder()
                        .recipient(recipient)
                        .type(type)
                        .relatedEntityId(groupEntityId)
                        .actorCount(0)
                        .recentActorIds("")
                        .build());
                        
        group.setUpdatedAt(LocalDateTime.now());
        group.setRead(false);
        group.setTitle(title);
        group.setBody(body);

        if (senderId != null) {
            String actorStr = String.valueOf(senderId);
            
            // Manage recent actors list (max 3, keep distinct, most recent first)
            List<String> currentActors = new ArrayList<>();
            if (group.getRecentActorIds() != null && !group.getRecentActorIds().isEmpty()) {
                currentActors.addAll(Arrays.asList(group.getRecentActorIds().split(",")));
            }
            
            // Only increment actorCount if this is a new actor
            if (!currentActors.contains(actorStr)) {
                group.setActorCount(group.getActorCount() + 1);
            }
            
            // Remove if exists to bring to front
            currentActors.remove(actorStr);
            currentActors.add(0, actorStr);
            
            // Keep only top 3
            if (currentActors.size() > 3) {
                currentActors = currentActors.subList(0, 3);
            }
            
            group.setRecentActorIds(String.join(",", currentActors));
        } else {
            // For system notifications with no sender
            if (group.getActorCount() == 0) {
                group.setActorCount(1);
            }
        }

        notificationGroupRepository.save(group);
    }

    @Transactional(readOnly = true)
    public Page<GroupedNotificationDto> getGroupedNotifications(Long recipientId, Pageable pageable) {
        Page<NotificationGroup> groups = notificationGroupRepository.findAllByRecipientIdOrderByUpdatedAtDesc(recipientId, pageable);
        
        // Batch fetch all actors across the whole page to avoid N+1 queries
        Set<Long> actorIdsToFetch = new LinkedHashSet<>();
        for (NotificationGroup g : groups.getContent()) {
            if (g.getRecentActorIds() != null && !g.getRecentActorIds().isEmpty()) {
                for (String idStr : g.getRecentActorIds().split(",")) {
                    actorIdsToFetch.add(Long.parseLong(idStr));
                }
            }
        }
        
        Map<Long, Member> membersById = memberRepository.findAllByIdIn(actorIdsToFetch)
                .stream()
                .collect(Collectors.toMap(Member::getId, m -> m));

        return groups.map(group -> {
            List<GroupedNotificationDto.ActorSummary> recentActors = new ArrayList<>();
            if (group.getRecentActorIds() != null && !group.getRecentActorIds().isEmpty()) {
                for (String idStr : group.getRecentActorIds().split(",")) {
                    Long id = Long.parseLong(idStr);
                    Member m = membersById.get(id);
                    if (m != null) {
                        String avatarUrl = (m.getImage() != null) ? m.getImage().getImageUrl() : null;
                        recentActors.add(new GroupedNotificationDto.ActorSummary(m.getName(), m.getUsername(), avatarUrl));
                    }
                }
            }
            
            String groupKey = group.getType() + ":" + group.getRelatedEntityId();

            return GroupedNotificationDto.builder()
                    .id(group.getId())
                    .groupKey(groupKey)
                    .type(group.getType())
                    .relatedEntityId(group.getRelatedEntityId())
                    .actorCount(group.getActorCount())
                    .isRead(group.isRead())
                    .updatedAt(group.getUpdatedAt())
                    .recentActors(recentActors)
                    .title(group.getTitle())
                    .body(group.getBody())
                    .build();
        });
    }

    @Transactional
    public void markGroupAsRead(Long recipientId, NotificationType type, String relatedEntityId) {
        notificationGroupRepository.markGroupAsRead(recipientId, type, relatedEntityId);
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

    @Transactional
    public void markAllAsRead(Long recipientId) {
        notificationGroupRepository.markAllAsReadByRecipient(recipientId);
        notificationRepository.markAllAsReadByRecipient(recipientId);
    }
}
