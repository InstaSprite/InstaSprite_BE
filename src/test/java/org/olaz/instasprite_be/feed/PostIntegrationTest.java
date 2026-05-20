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



    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("Should block post uploads after hitting rate limit capacity")
    void testPostUploadSpamRateLimit() throws Exception {
        // Setup a test member
        Member member = Member.builder()
                .username("spammer")
                .name("Spammer")
                .email("spammer@example.com")
                .password("password123")
                .provider(MemberProvider.LOCAL)
                .build();
        member.verifyEmail();
        member = memberRepository.save(member);

        given(authUtil.getLoginMemberId()).willReturn(member.getId());
        given(authUtil.getLoginMember()).willReturn(member);

        int capacity = (int) RateLimitPolicy.POST_UPLOAD_CAPACITY;
        // Exhaust the capacity
        for (int i = 0; i < capacity; i++) {
            String initBody = "{\"files\":[{\"contentType\":\"image/png\"}]}";
            mockMvc.perform(post("/api/v1/posts/upload-init")
                            .contentType("application/json")
                            .content(initBody))
                    .andExpect(status().isOk());
        }

        // The next one should return 429 Too Many Requests
        String initBody = "{\"files\":[{\"contentType\":\"image/png\"}]}";
        mockMvc.perform(post("/api/v1/posts/upload-init")
                        .contentType("application/json")
                        .content(initBody))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    @DisplayName("Should block comment spam after hitting comment rate limit")
    void testCommentSpamRateLimit() throws Exception {
        Member member = Member.builder()
                .username("commenter")
                .name("Commenter")
                .email("commenter@example.com")
                .password("password123")
                .provider(MemberProvider.LOCAL)
                .build();
        member.verifyEmail();
        member = memberRepository.save(member);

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
        Member member = Member.builder()
                .username("liker")
                .name("Liker")
                .email("liker@example.com")
                .password("password123")
                .provider(MemberProvider.LOCAL)
                .build();
        member.verifyEmail();
        member = memberRepository.save(member);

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
