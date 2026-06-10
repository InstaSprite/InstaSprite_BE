package org.olaz.instasprite_be.member.controller;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.olaz.instasprite_be.member.dto.RefreshTokenRequest;
import org.olaz.instasprite_be.member.service.TokenStoreService;
import org.olaz.instasprite_be.global.config.metrics.MetricsStore;
import org.olaz.instasprite_be.global.config.security.JwtAuthenticationFilter;
import org.olaz.instasprite_be.global.util.JwtUtil;
import org.olaz.instasprite_be.global.util.UrlConstant;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = LogoutController.class)
@AutoConfigureMockMvc(addFilters = false) // Bypass Spring Security filters for unit test
@DisplayName("LogoutController Unit Tests")
class LogoutControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private TokenStoreService tokenStoreService;

    @MockBean
    private JwtUtil jwtUtil;

    @MockBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @MockBean
    private MetricsStore metricsStore;

    @Test
    @DisplayName("should explicitly revoke token and return 200 on logout")
    void logout_success() throws Exception {
        RefreshTokenRequest request = new RefreshTokenRequest("valid-token");

        given(jwtUtil.isRefreshToken("valid-token")).willReturn(true);
        given(jwtUtil.getMemberIdFromToken("valid-token")).willReturn("1");

        mockMvc.perform(post(UrlConstant.API_BASE_V1 + UrlConstant.AUTH_LOGOUT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.code").value("M005"));

        verify(tokenStoreService).revokeToken("1", "valid-token");
    }

    @Test
    @DisplayName("should return 200 even if token is invalid to prevent token enumeration")
    void logout_invalidToken_returns200() throws Exception {
        RefreshTokenRequest request = new RefreshTokenRequest("invalid-token");

        given(jwtUtil.isRefreshToken("invalid-token")).willReturn(false);

        mockMvc.perform(post(UrlConstant.API_BASE_V1 + UrlConstant.AUTH_LOGOUT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.code").value("M005"));
    }
}
