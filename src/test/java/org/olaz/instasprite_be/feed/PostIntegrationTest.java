package org.olaz.instasprite_be.feed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.stream.IntStream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import org.olaz.instasprite_be.feed.dto.CommentUploadRequest;
import org.olaz.instasprite_be.global.BaseIntegrationTest;
import org.olaz.instasprite_be.global.util.AuthUtil;
import org.olaz.instasprite_be.global.util.ratelimit.RateLimitPolicy;
import org.olaz.instasprite_be.member.entity.Member;
import org.olaz.instasprite_be.global.enums.MemberProvider;

import com.fasterxml.jackson.databind.ObjectMapper;

@AutoConfigureMockMvc(addFilters = false) // Bypass JWT filter for testing controllers directly
class PostIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AuthUtil authUtil;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("Should block post uploads after hitting rate limit capacity")
    void testPostUploadSpamRateLimit() throws Exception {
        // Setup a test member
        Member member = memberRepository.save(Member.builder()
                .username("spammer")
                .name("Spammer")
                .email("spammer@example.com")
                .password("password123")
                .provider(MemberProvider.LOCAL)
                .build());

        given(authUtil.getLoginMemberId()).willReturn(member.getId());
        given(authUtil.getLoginMember()).willReturn(member);

        int capacity = (int) RateLimitPolicy.POST_UPLOAD_CAPACITY;
        
        // 1x1 transparent PNG to pass ImageIO.read() validation
        byte[] validPng = new byte[] {
            (byte)0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D,
            0x49, 0x48, 0x44, 0x52, 0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01, 0x08,
            0x06, 0x00, 0x00, 0x00, 0x1F, 0x15, (byte)0xC4, (byte)0x89, 0x00, 0x00, 0x00, 0x0A, 0x49,
            0x44, 0x41, 0x54, 0x78, (byte)0x9C, 0x63, 0x00, 0x01, 0x00, 0x00, 0x05, 0x00, 0x01,
            0x0D, 0x0A, 0x2D, (byte)0xB4, 0x00, 0x00, 0x00, 0x00, 0x49, 0x45, 0x4E, 0x44, (byte)0xAE,
            0x42, 0x60, (byte)0x82
        };
        MockMultipartFile dummyFile = new MockMultipartFile("postImages", "dummy.png", "image/png", validPng);

        // Exhaust the capacity
        for (int i = 0; i < capacity; i++) {
            mockMvc.perform(multipart("/api/v1/posts")
                            .file(dummyFile)
                            .param("content", "Spam post " + i)
                            .param("commentFlag", "true"))
                    .andExpect(status().isOk());
        }

        // The next one should return 429 Too Many Requests
        mockMvc.perform(multipart("/api/v1/posts")
                        .file(dummyFile)
                        .param("content", "One too many")
                        .param("commentFlag", "true"))
                .andExpect(status().isTooManyRequests());

        // Verify only allowed number of posts made it to DB
        assertThat(postRepository.count()).isEqualTo(capacity);
    }

    @Test
    @DisplayName("Should block comment spam after hitting comment rate limit")
    void testCommentSpamRateLimit() throws Exception {
        Member member = memberRepository.save(Member.builder()
                .username("commenter")
                .name("Commenter")
                .email("commenter@example.com")
                .password("password123")
                .provider(MemberProvider.LOCAL)
                .build());

        org.olaz.instasprite_be.feed.entity.Post post = postRepository.save(org.olaz.instasprite_be.feed.entity.Post.builder()
                .content("Target post")
                .member(member)
                .commentFlag(true)
                .build());

        given(authUtil.getLoginMemberId()).willReturn(member.getId());
        given(authUtil.getLoginMember()).willReturn(member);

        int capacity = (int) RateLimitPolicy.COMMENT_CREATE_CAPACITY;

        for (int i = 0; i < capacity; i++) {
            CommentUploadRequest request = new CommentUploadRequest(post.getId(), 0L, "Spam comment " + i);
            mockMvc.perform(post("/api/v1/comments")
                            .contentType("application/json")
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk());
        }

        CommentUploadRequest finalReq = new CommentUploadRequest(post.getId(), 0L, "One too many comments");
        mockMvc.perform(post("/api/v1/comments")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(finalReq)))
                .andExpect(status().isTooManyRequests());

        assertThat(commentRepository.count()).isEqualTo(capacity);
    }

    @Test
    @DisplayName("Should block like spam after hitting like rate limit")
    void testLikeSpamRateLimit() throws Exception {
        Member member = memberRepository.save(Member.builder()
                .username("liker")
                .name("Liker")
                .email("liker@example.com")
                .password("password123")
                .provider(MemberProvider.LOCAL)
                .build());

        given(authUtil.getLoginMemberId()).willReturn(member.getId());
        given(authUtil.getLoginMember()).willReturn(member);

        int capacity = (int) RateLimitPolicy.LIKE_CAPACITY;

        // We create enough posts to like
        for (int i = 0; i < capacity; i++) {
            org.olaz.instasprite_be.feed.entity.Post post = postRepository.save(org.olaz.instasprite_be.feed.entity.Post.builder()
                    .content("Target post " + i)
                    .member(member)
                    .build());
            
            mockMvc.perform(post("/api/v1/posts/like")
                            .param("postId", String.valueOf(post.getId())))
                    .andExpect(status().isOk());
        }

        org.olaz.instasprite_be.feed.entity.Post extraPost = postRepository.save(org.olaz.instasprite_be.feed.entity.Post.builder()
                .content("Extra post")
                .member(member)
                .build());

        mockMvc.perform(post("/api/v1/posts/like")
                        .param("postId", String.valueOf(extraPost.getId())))
                .andExpect(status().isTooManyRequests());
        
        assertThat(postLikeRepository.count()).isEqualTo(capacity);
    }
}
