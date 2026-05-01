package org.olaz.instasprite_be.search;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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

        // Exhaust the capacity
        for (int i = 0; i < capacity; i++) {
            mockMvc.perform(get("/api/v1/search")
                            .param("q", "pixelart")
                            .param("page", "1")
                            .param("size", "10"))
                    .andExpect(status().isOk());
        }

        // The next one should return 429
        mockMvc.perform(get("/api/v1/search")
                        .param("q", "pixelart")
                        .param("page", "1")
                        .param("size", "10"))
                .andExpect(status().isTooManyRequests());
    }
}
