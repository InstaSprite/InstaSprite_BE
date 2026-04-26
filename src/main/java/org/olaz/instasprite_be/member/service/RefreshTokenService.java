package org.olaz.instasprite_be.member.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.olaz.instasprite_be.member.dto.JwtDto;
import org.olaz.instasprite_be.member.entity.Member;
import org.olaz.instasprite_be.member.exception.ExpiredRefreshTokenException;
import org.olaz.instasprite_be.member.exception.JwtInvalidException;
import org.olaz.instasprite_be.member.repository.MemberRepository;
import org.olaz.instasprite_be.global.util.JwtUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service for handling JWT token refresh
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private final JwtUtil jwtUtil;
    private final MemberRepository memberRepository;
    private final TokenStoreService tokenStoreService;
    
    @Value("${jwt.refresh-token-expires}")
    private long refreshTokenValidity;

    /**
     * Refresh access token using refresh token
     */
    @Transactional
    public JwtDto refreshToken(String refreshToken) {
        log.info("Token refresh attempt");

        // Validate refresh token
        if (!jwtUtil.isRefreshToken(refreshToken)) {
            throw new JwtInvalidException();
        }

        try {
            // Get member ID from refresh token
            String memberId = jwtUtil.getMemberIdFromToken(refreshToken);
            
            // Find member
            Member member = memberRepository.findById(Long.parseLong(memberId))
                .orElseThrow(() -> new JwtInvalidException());

            // Reuse detection & Rotation logic
            if (!tokenStoreService.isValidAndRemove(memberId, refreshToken)) {
                log.warn("Reuse detection triggered! Token not found in Redis for member: {}", member.getUsername());
                tokenStoreService.revokeAllUserTokens(memberId);
                throw new JwtInvalidException();
            }

            // Generate new tokens
            JwtDto newTokens = jwtUtil.generateTokenDto(member);
            
            // Save the new refresh token
            tokenStoreService.saveRefreshToken(memberId, newTokens.getRefreshToken(), refreshTokenValidity);
            
            log.info("Token refresh successful for member: {}", member.getUsername());
            return newTokens;

        } catch (Exception e) {
            log.error("Token refresh failed", e);
            throw new ExpiredRefreshTokenException();
        }
    }
}
