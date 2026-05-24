WITH grouped_notifs AS (
    SELECT 
        n.recipient_id,
        n.notification_type,
        COALESCE(n.related_entity_id, n.notification_id::varchar) as grp_related_entity_id,
        COUNT(DISTINCT n.sender_id) as actor_count,
        bool_and(n.is_read) as is_read,
        MAX(n.created_at) as updated_at,
        MIN(n.created_at) as created_at
    FROM notification n
    GROUP BY n.recipient_id, n.notification_type, COALESCE(n.related_entity_id, n.notification_id::varchar)
)
INSERT INTO notification_group (
    notification_group_id,
    recipient_id,
    notification_type,
    related_entity_id,
    actor_count,
    is_read,
    updated_at,
    recent_actor_ids,
    title,
    body,
    created_at
)
SELECT 
    gen_random_uuid(),
    g.recipient_id,
    g.notification_type,
    g.grp_related_entity_id,
    g.actor_count,
    g.is_read,
    g.updated_at,
    (
        SELECT string_agg(s.sender_id::varchar, ',' ORDER BY s.max_created DESC)
        FROM (
            SELECT n2.sender_id, MAX(n2.created_at) as max_created
            FROM notification n2
            WHERE n2.recipient_id = g.recipient_id 
              AND n2.notification_type = g.notification_type
              AND COALESCE(n2.related_entity_id, n2.notification_id::varchar) = g.grp_related_entity_id
              AND n2.sender_id IS NOT NULL
            GROUP BY n2.sender_id
            ORDER BY max_created DESC
            LIMIT 3
        ) s
    ) as recent_actor_ids,
    (
        SELECT title FROM notification n3 
        WHERE n3.recipient_id = g.recipient_id 
          AND n3.notification_type = g.notification_type
          AND COALESCE(n3.related_entity_id, n3.notification_id::varchar) = g.grp_related_entity_id
        ORDER BY created_at DESC LIMIT 1
    ) as title,
    (
        SELECT body FROM notification n3 
        WHERE n3.recipient_id = g.recipient_id 
          AND n3.notification_type = g.notification_type
          AND COALESCE(n3.related_entity_id, n3.notification_id::varchar) = g.grp_related_entity_id
        ORDER BY created_at DESC LIMIT 1
    ) as body,
    g.created_at
FROM grouped_notifs g
ON CONFLICT (recipient_id, notification_type, related_entity_id) DO NOTHING;
