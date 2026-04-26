CREATE TABLE hashtags (
    hashtag_id    BIGSERIAL PRIMARY KEY,
    hashtag_name  VARCHAR(100) NOT NULL UNIQUE,
    hashtag_count INTEGER NOT NULL DEFAULT 1
);

CREATE TABLE hashtag_posts (
    hashtag_post_id BIGSERIAL PRIMARY KEY,
    hashtag_id      BIGINT NOT NULL REFERENCES hashtags(hashtag_id) ON DELETE CASCADE,
    post_id         BIGINT NOT NULL REFERENCES posts(post_id) ON DELETE CASCADE,
    UNIQUE (hashtag_id, post_id)
);

CREATE INDEX idx_hashtag_posts_post_id ON hashtag_posts(post_id);
CREATE INDEX idx_hashtag_posts_hashtag_id ON hashtag_posts(hashtag_id);
CREATE INDEX idx_hashtags_name ON hashtags(hashtag_name);
