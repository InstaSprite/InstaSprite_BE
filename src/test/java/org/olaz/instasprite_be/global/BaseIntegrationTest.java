package org.olaz.instasprite_be.global;

import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;

import org.olaz.instasprite_be.feed.repository.CommentRepository;
import org.olaz.instasprite_be.feed.repository.PostLikeRepository;
import org.olaz.instasprite_be.feed.repository.PostRepository;
import org.olaz.instasprite_be.feed.repository.PostImageRepository;
import org.olaz.instasprite_be.feed.repository.BookmarkRepository;
import org.olaz.instasprite_be.follow.repository.FollowRepository;
import org.olaz.instasprite_be.member.repository.MemberRepository;
import org.olaz.instasprite_be.global.util.ratelimit.InMemoryRateLimiter;

import org.springframework.boot.test.mock.mockito.MockBean;
import org.olaz.instasprite_be.global.util.AuthUtil;
import org.olaz.instasprite_be.member.service.EmailVerificationService;

@SpringBootTest
@ActiveProfiles("test")
public abstract class BaseIntegrationTest {

    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    static GenericContainer<?> redis = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    static RabbitMQContainer rabbit = new RabbitMQContainer("rabbitmq:3-management");

    static {
        postgres.start();
        redis.start();
        rabbit.start();
    }

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
        registry.add("spring.rabbitmq.host", rabbit::getHost);
        registry.add("spring.rabbitmq.port", rabbit::getAmqpPort);
        registry.add("spring.rabbitmq.username", rabbit::getAdminUsername);
        registry.add("spring.rabbitmq.password", rabbit::getAdminPassword);
    }

    @Autowired protected MemberRepository memberRepository;
    @Autowired protected PostRepository postRepository;
    @Autowired protected FollowRepository followRepository;
    @Autowired protected PostLikeRepository postLikeRepository;
    @Autowired protected CommentRepository commentRepository;
    @Autowired protected PostImageRepository postImageRepository;
    @Autowired protected BookmarkRepository bookmarkRepository;
    @Autowired protected org.olaz.instasprite_be.notification.repository.NotificationRepository notificationRepository;
    @Autowired protected org.olaz.instasprite_be.notification.repository.NotificationGroupRepository notificationGroupRepository;
    @Autowired protected org.olaz.instasprite_be.notification.repository.MemberFcmTokenRepository memberFcmTokenRepository;
    @Autowired protected InMemoryRateLimiter inMemoryRateLimiter;
    @Autowired protected CacheManager cacheManager;
    @MockBean protected AuthUtil authUtil;
    @MockBean protected EmailVerificationService emailVerificationService;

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
        notificationRepository.deleteAllInBatch();
        notificationGroupRepository.deleteAllInBatch();
        memberFcmTokenRepository.deleteAllInBatch();
        memberRepository.deleteAllInBatch();

        // Clear rate limiters and caches
        inMemoryRateLimiter.clear();
        cacheManager.getCacheNames().forEach(name -> cacheManager.getCache(name).clear());
    }
}
