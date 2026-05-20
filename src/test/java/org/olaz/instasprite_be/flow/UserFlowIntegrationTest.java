package org.olaz.instasprite_be.flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.olaz.instasprite_be.feed.dto.CommentUploadRequest;
import org.olaz.instasprite_be.global.BaseIntegrationTest;
import org.olaz.instasprite_be.member.dto.LocalLoginRequest;
import org.olaz.instasprite_be.member.dto.LocalRegisterRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.olaz.instasprite_be.member.service.EmailVerificationService;

@AutoConfigureMockMvc // Important: We do not use addFilters = false here because we want to test real JWT auth
public class UserFlowIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private org.olaz.instasprite_be.feed.repository.PostRepository postRepository;

    @org.springframework.beans.factory.annotation.Value("${app.upload.base-dir}")
    private String baseUploadDir;

    @Autowired
    private ObjectMapper objectMapper;



    @Test
    @DisplayName("Simulate a full end-to-end user flow: register, login, post, follow, like, comment")
    void simulateFullUserFlow() throws Exception {
        org.springframework.test.util.ReflectionTestUtils.setField(authUtil, "memberRepository", memberRepository);
        org.mockito.Mockito.when(authUtil.getLoginMemberId()).thenCallRealMethod();
        org.mockito.Mockito.when(authUtil.getLoginMember()).thenCallRealMethod();

        // 1. User A Registration
        LocalRegisterRequest userARegister = new LocalRegisterRequest(
                "user_a", "User A", "user_a@example.com", "Password123"
        );
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(userARegister)))
                .andExpect(status().isOk());

        // 2. User A Login
        LocalLoginRequest userALogin = new LocalLoginRequest("user_a", "Password123", null);
        MvcResult loginAResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(userALogin)))
                .andExpect(status().isOk())
                .andReturn();
        
        JsonNode loginAResponse = objectMapper.readTree(loginAResult.getResponse().getContentAsString());
        String tokenA = loginAResponse.path("data").path("accessToken").asText();
        assertThat(tokenA).isNotBlank();

        memberRepository.findByUsername("user_a").ifPresent(m -> {
            m.verifyEmail();
            memberRepository.save(m);
        });

        // 3. User B Registration & Login
        LocalRegisterRequest userBRegister = new LocalRegisterRequest(
                "user_b", "User B", "user_b@example.com", "Password123"
        );
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(userBRegister)))
                .andExpect(status().isOk());

        LocalLoginRequest userBLogin = new LocalLoginRequest("user_b", "Password123", null);
        MvcResult loginBResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(userBLogin)))
                .andExpect(status().isOk())
                .andReturn();

        org.olaz.instasprite_be.member.entity.Member userB = memberRepository.findByUsername("user_b").orElseThrow();
        userB.verifyEmail();
        memberRepository.save(userB);

        JsonNode loginBResponse = objectMapper.readTree(loginBResult.getResponse().getContentAsString());
        String tokenB = loginBResponse.path("data").path("accessToken").asText();
        assertThat(tokenB).isNotBlank();

        // 4. User A Creates a Post (two-step: upload-init → commit)
        String initBody = "{\"files\":[{\"contentType\":\"image/png\"}]}";
        MvcResult initResult = mockMvc.perform(post("/api/v1/posts/upload-init")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(initBody)
                        .header("Authorization", "Bearer " + tokenA))
                .andDo(org.springframework.test.web.servlet.result.MockMvcResultHandlers.print())
                .andExpect(status().isOk())
                .andReturn();

        JsonNode initResponse = objectMapper.readTree(initResult.getResponse().getContentAsString());
        Long postId = initResponse.path("data").path("postId").asLong();
        assertThat(postId).isGreaterThan(0);

        String key = initResponse.path("data").path("uploads").get(0).path("key").asText();
        java.nio.file.Path filePath = java.nio.file.Paths.get(baseUploadDir).resolve(key);
        java.nio.file.Files.createDirectories(filePath.getParent());
        java.nio.file.Files.write(filePath, new byte[]{1, 2, 3});

        String commitBody = objectMapper.writeValueAsString(
                java.util.Map.of(
                        "postId", postId,
                        "content", "Hello world from User A!",
                        "commentFlag", true,
                        "hashtags", java.util.List.of()
                ));
        mockMvc.perform(post("/api/v1/posts/commit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(commitBody)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk());

        assertThat(postRepository.count()).isEqualTo(1);

        // 5. User B Follows User A
        mockMvc.perform(post("/api/v1/{followMemberUsername}/follow", "user_a")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk());
        assertThat(followRepository.count()).isEqualTo(1);

        // 6. User B Retrieves User A's profile to see the post
        mockMvc.perform(get("/api/v1/accounts/{username}/posts", "user_a")
                        .param("page", "1")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk());

        // 7. User B Likes User A's Post
        mockMvc.perform(post("/api/v1/posts/like")
                        .param("postId", String.valueOf(postId))
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk());
        assertThat(postLikeRepository.count()).isEqualTo(1);

        // 8. User B Comments on User A's Post
        CommentUploadRequest commentRequest = new CommentUploadRequest(postId, 0L, "Great post User A!");
        mockMvc.perform(post("/api/v1/comments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(commentRequest))
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk());
        assertThat(commentRepository.count()).isEqualTo(1);
    }
}
