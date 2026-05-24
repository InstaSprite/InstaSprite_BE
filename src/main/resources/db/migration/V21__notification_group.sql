CREATE TABLE notification_group (
    notification_group_id UUID PRIMARY KEY NOT NULL,
    recipient_id BIGINT NOT NULL,
    notification_type VARCHAR(255) NOT NULL,
    related_entity_id VARCHAR(255) NOT NULL,
    actor_count INTEGER NOT NULL,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    recent_actor_ids VARCHAR(255),
    title VARCHAR(255),
    body VARCHAR(255),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    
    CONSTRAINT fk_notif_group_recipient FOREIGN KEY (recipient_id) REFERENCES member (member_id),
    CONSTRAINT uk_notif_group_recipient_type_entity UNIQUE (recipient_id, notification_type, related_entity_id)
);
