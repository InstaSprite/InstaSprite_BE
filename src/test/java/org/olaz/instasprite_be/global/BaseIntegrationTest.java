package org.olaz.instasprite_be.global;

import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.cache.CacheManager;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import org.olaz.instasprite_be.feed.repository.CommentRepository;
import org.olaz.instasprite_be.feed.repository.PostLikeRepository;
import org.olaz.instasprite_be.feed.repository.PostRepository;
import org.olaz.instasprite_be.feed.repository.PostImageRepository;
import org.olaz.instasprite_be.feed.repository.BookmarkRepository;
import org.olaz.instasprite_be.follow.repository.FollowRepository;
import org.olaz.instasprite_be.member.repository.MemberRepository;
import org.olaz.instasprite_be.global.util.ratelimit.InMemoryRateLimiter;

@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
public abstract class BaseIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Container
    @ServiceConnection(name = "redis")
    static GenericContainer<?> redis = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    @Container
    @ServiceConnection
    static RabbitMQContainer rabbit = new RabbitMQContainer("rabbitmq:3-management");

    @Autowired protected MemberRepository memberRepository;
    @Autowired protected PostRepository postRepository;
    @Autowired protected FollowRepository followRepository;
    @Autowired protected PostLikeRepository postLikeRepository;
    @Autowired protected CommentRepository commentRepository;
    @Autowired protected PostImageRepository postImageRepository;
    @Autowired protected BookmarkRepository bookmarkRepository;
    @Autowired protected InMemoryRateLimiter inMemoryRateLimiter;
    @Autowired protected CacheManager cacheManager;

    @AfterEach
    void cleanUpDatabase() {
        // Since we are running many integration tests in the same context,
        // we clean up the tables instead of recreating the context.
        // We delete in reverse dependency order
        commentRepository.deleteAllInBatch();
        postLikeRepository.deleteAllInBatch();
        bookmarkRepository.deleteAllInBatch();
        postImageRepository.deleteAllInBatch();
        followRepository.deleteAllInBatch();
        postRepository.deleteAllInBatch();
        memberRepository.deleteAllInBatch();

        // Clear rate limiters and caches
        inMemoryRateLimiter.clear();
        cacheManager.getCacheNames().forEach(name -> cacheManager.getCache(name).clear());
    }
}
