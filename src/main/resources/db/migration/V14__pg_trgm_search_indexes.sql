CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE INDEX IF NOT EXISTS idx_member_username_trgm
    ON member USING gin (member_username gin_trgm_ops);

CREATE INDEX IF NOT EXISTS idx_post_content_trgm
    ON posts USING gin (post_content gin_trgm_ops);
