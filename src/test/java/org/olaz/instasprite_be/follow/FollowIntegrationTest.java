package org.olaz.instasprite_be.follow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import org.olaz.instasprite_be.global.BaseIntegrationTest;
import org.olaz.instasprite_be.global.util.AuthUtil;
import org.olaz.instasprite_be.global.util.ratelimit.RateLimitPolicy;
import org.olaz.instasprite_be.member.entity.Member;
import org.olaz.instasprite_be.global.enums.MemberProvider;

@AutoConfigureMockMvc(addFilters = false)
class FollowIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AuthUtil authUtil;

    @Test
    @DisplayName("Should block follow spam after hitting rate limit")
    void testFollowSpamRateLimit() throws Exception {
//        Member spammer = memberRepository.save(Member.builder()
//                .username("followSpammer")
//                .provider(MemberProvider.LOCAL)
//                .build());
        Member spammer = memberRepository.save(Member.builder()
                .username("followSpammer")
                .name("Spammer")
                .email("spammer@example.com")
                .password("password123")
                .provider(MemberProvider.LOCAL)
                .build());
        given(authUtil.getLoginMemberId()).willReturn(spammer.getId());
        given(authUtil.getLoginMember()).willReturn(spammer);

        // Set up SecurityContext for @CacheEvict SpEL expression
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(spammer.getUsername(), null, null)
        );

        int capacity = (int) RateLimitPolicy.FOLLOW_CAPACITY;

        // Exhaust the capacity
        for (int i = 0; i < capacity; i++) {
//            Member target = memberRepository.save(Member.builder()
//                    .username("target" + i)
//                    .provider(MemberProvider.LOCAL)
//                    .build());

            Member target = memberRepository.save(Member.builder()
                    .username("target" + i)
                    .name("Spammer" + i)
                    .email("spammer" + i + "@example.com")
                    .password("password123")
                    .provider(MemberProvider.LOCAL)
                    .build());

            mockMvc.perform(post("/api/v1/" + target.getUsername() + "/follow"))
                    .andExpect(status().isOk());
        }

        // The next one should return 429
        Member extraTarget = memberRepository.save(Member.builder()
                .username("extraTarget")
                .name("Extra Target")
                .email("extraTarget@example.com")
                .password("password123")
                .provider(MemberProvider.LOCAL)
                .build());

        mockMvc.perform(post("/api/v1/" + extraTarget.getUsername() + "/follow"))
                .andExpect(status().isTooManyRequests());

        assertThat(followRepository.count()).isEqualTo(capacity);
    }
}
