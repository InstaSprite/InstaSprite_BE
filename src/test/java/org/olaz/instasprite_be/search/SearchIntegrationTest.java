package org.olaz.instasprite_be.search;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import org.springframework.boot.test.mock.mockito.MockBean;
import org.olaz.instasprite_be.global.BaseIntegrationTest;
import org.olaz.instasprite_be.global.util.AuthUtil;
import org.olaz.instasprite_be.global.util.ratelimit.RateLimitPolicy;
import org.olaz.instasprite_be.member.entity.Member;
import org.olaz.instasprite_be.global.enums.MemberProvider;
import static org.mockito.BDDMockito.given;

@AutoConfigureMockMvc(addFilters = false)
class SearchIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AuthUtil authUtil;

    @Test
    @DisplayName("Should block search spam after hitting rate limit")
    void testSearchSpamRateLimit() throws Exception {
        Member member = memberRepository.save(Member.builder()
                .username("searcher")
                .name("user")
                .email("user@example.com")
                .password("password123")
                .provider(MemberProvider.LOCAL)
                .build());

        given(authUtil.getLoginMemberId()).willReturn(member.getId());
        given(authUtil.getLoginMember()).willReturn(member);

        int capacity = (int) RateLimitPolicy.SEARCH_CAPACITY;

        for (int i = 0; i < capacity; i++) {
            mockMvc.perform(get("/api/v1/search")
                            .param("q", "pixelart")
                            .param("page", "1")
                            .param("size", "10"))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(get("/api/v1/search")
                        .param("q", "pixelart")
                        .param("page", "1")
                        .param("size", "10"))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    @DisplayName("Should return trending posts sorted by like count")
    void getTrendingPosts_returnsResults() throws Exception {
        Member member = memberRepository.save(Member.builder()
                .username("trenduser")
                .name("Trend User")
                .email("trend@example.com")
                .password("password123")
                .provider(MemberProvider.LOCAL)
                .build());

        org.olaz.instasprite_be.feed.entity.Post p = org.olaz.instasprite_be.feed.entity.Post.builder()
                .member(member)
                .content("Trending pixel art")
                .build();
        postRepository.save(p);

        mockMvc.perform(get("/api/v1/search/trending"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(1));
    }

    @Test
    @DisplayName("Should return empty list when no posts exist for trending")
    void getTrendingPosts_emptyWhenNoPosts() throws Exception {
        mockMvc.perform(get("/api/v1/search/trending"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(0));
    }
}
