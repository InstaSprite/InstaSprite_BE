ALTER TABLE posts ADD COLUMN post_status VARCHAR(20) NOT NULL DEFAULT 'PUBLISHED';
CREATE INDEX idx_posts_status ON posts(post_status);
