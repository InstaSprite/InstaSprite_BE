package org.olaz.instasprite_be.notification.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.olaz.instasprite_be.member.entity.Member;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "notification_group",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_notif_group_recipient_type_entity",
                columnNames = {"recipient_id", "notification_type", "related_entity_id"}
        )
)
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@EntityListeners(AuditingEntityListener.class)
public class NotificationGroup {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "notification_group_id", updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recipient_id", nullable = false)
    private Member recipient;

    @Enumerated(EnumType.STRING)
    @Column(name = "notification_type", nullable = false)
    private NotificationType type;

    @Column(name = "related_entity_id", nullable = false)
    private String relatedEntityId;

    @Column(name = "actor_count", nullable = false)
    private int actorCount;

    @Column(name = "is_read", nullable = false)
    @Builder.Default
    private boolean isRead = false;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    // Comma-separated list of member IDs
    @Column(name = "recent_actor_ids")
    private String recentActorIds;

    // For ungrouped types (like SYSTEM, or if we want to store specific text)
    @Column(name = "title")
    private String title;

    @Column(name = "body")
    private String body;
    
    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
