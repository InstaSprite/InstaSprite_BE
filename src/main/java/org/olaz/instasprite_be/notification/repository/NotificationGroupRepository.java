package org.olaz.instasprite_be.notification.repository;

import org.olaz.instasprite_be.notification.entity.NotificationGroup;
import org.olaz.instasprite_be.notification.entity.NotificationType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface NotificationGroupRepository extends JpaRepository<NotificationGroup, UUID> {

    Optional<NotificationGroup> findByRecipientIdAndTypeAndRelatedEntityId(
            Long recipientId, NotificationType type, String relatedEntityId);

    Page<NotificationGroup> findAllByRecipientIdOrderByUpdatedAtDesc(
            Long recipientId, Pageable pageable);

    @Modifying
    @Query("UPDATE NotificationGroup g SET g.isRead = true WHERE g.recipient.id = :recipientId AND g.type = :type AND g.relatedEntityId = :relatedEntityId")
    int markGroupAsRead(
            @Param("recipientId") Long recipientId,
            @Param("type") NotificationType type,
            @Param("relatedEntityId") String relatedEntityId);

    @Modifying
    @Query("UPDATE NotificationGroup g SET g.isRead = true WHERE g.recipient.id = :recipientId AND g.isRead = false")
    int markAllAsReadByRecipient(@Param("recipientId") Long recipientId);
}
