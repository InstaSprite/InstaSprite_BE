package org.olaz.instasprite_be.member.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.olaz.instasprite_be.member.dto.RefreshTokenRequest;
import org.olaz.instasprite_be.member.service.TokenStoreService;
import org.olaz.instasprite_be.global.result.ResultCode;
import org.olaz.instasprite_be.global.result.ResultResponse;
import org.olaz.instasprite_be.global.util.JwtUtil;
import org.olaz.instasprite_be.global.util.UrlConstant;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@Tag(name = "Authentication API")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping(UrlConstant.API_BASE_V1)
public class LogoutController {

    private final TokenStoreService tokenStoreService;
    private final JwtUtil jwtUtil;

    @Operation(summary = "Logout user")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "M005 - Logged out successfully."),
        @ApiResponse(responseCode = "400", description = "J001 - Invalid token.")
    })
    @PostMapping(UrlConstant.AUTH_LOGOUT)
    public ResponseEntity<ResultResponse> logout(@Valid @RequestBody RefreshTokenRequest request) {
        log.info("Logout request received");

        String refreshToken = request.getRefreshToken();

        if (jwtUtil.isRefreshToken(refreshToken)) {
            try {
                String memberId = jwtUtil.getMemberIdFromToken(refreshToken);
                tokenStoreService.revokeToken(memberId, refreshToken);
                log.info("Successfully logged out member: {}", memberId);
            } catch (Exception e) {
                log.warn("Failed to extract member ID from refresh token during logout", e);
            }
        } else {
            log.warn("Invalid refresh token provided during logout");
        }

        // Always return success to prevent token enumeration
        return ResponseEntity.ok(ResultResponse.of(ResultCode.LOGOUT_SUCCESS));
    }
}
