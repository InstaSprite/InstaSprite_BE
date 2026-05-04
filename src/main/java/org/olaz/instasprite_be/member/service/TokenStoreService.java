package org.olaz.instasprite_be.member.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.olaz.instasprite_be.member.entity.Member;
import org.olaz.instasprite_be.member.entity.RefreshToken;
import org.olaz.instasprite_be.member.repository.MemberRepository;
import org.olaz.instasprite_be.member.repository.RefreshTokenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Service for managing JWT refresh tokens in PostgreSQL.
 * Supports token rotation, reuse detection, and SHA-256 hashing.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TokenStoreService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final MemberRepository memberRepository;

    /**
     * Store a hashed refresh token in PostgreSQL.
     */
    @Transactional
    public void saveRefreshToken(String memberId, String refreshToken, long expiryInMillis) {
        Member member = memberRepository.findById(Long.parseLong(memberId))
                .orElseThrow(() -> new IllegalArgumentException("Member not found"));

        String tokenHash = hashToken(refreshToken);
        LocalDateTime expiresAt = LocalDateTime.now().plusNanos(expiryInMillis * 1_000_000);

        RefreshToken tokenEntity = RefreshToken.builder()
                .member(member)
                .tokenHash(tokenHash)
                .expiresAt(expiresAt)
                .build();

        refreshTokenRepository.save(tokenEntity);
        log.info("Saved persistent refresh token for member: {}", memberId);
    }

    /**
     * Validates a refresh token and immediately removes it to enforce rotation.
     * Returns true if the token existed (was valid).
     */
    @Transactional
    public boolean isValidAndRemove(String memberId, String refreshToken) {
        String tokenHash = hashToken(refreshToken);
        Optional<RefreshToken> tokenOpt = refreshTokenRepository.findByTokenHash(tokenHash);
        
        if (tokenOpt.isPresent()) {
            RefreshToken token = tokenOpt.get();
            // Verify it actually belongs to this member and hasn't expired
            if (token.getMember().getId().equals(Long.parseLong(memberId)) 
                    && token.getExpiresAt().isAfter(LocalDateTime.now())) {
                refreshTokenRepository.delete(token);
                return true;
            } else {
                // If it belongs to someone else or is expired, still delete it but return false
                refreshTokenRepository.delete(token);
            }
        }
        return false;
    }

    /**
     * Revokes a specific refresh token (used for logout).
     */
    @Transactional
    public void revokeToken(String memberId, String refreshToken) {
        String tokenHash = hashToken(refreshToken);
        refreshTokenRepository.deleteByTokenHash(tokenHash);
        log.info("Revoked specific refresh token for member: {}", memberId);
    }

    /**
     * Revokes all refresh tokens for a user (used for reuse detection / full logout).
     */
    @Transactional
    public void revokeAllUserTokens(String memberId) {
        refreshTokenRepository.deleteAllByMemberId(Long.parseLong(memberId));
        log.warn("Revoked all persistent refresh tokens for member: {}", memberId);
    }

    /**
     * Securely hash the refresh token using SHA-256.
     */
    private String hashToken(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(token.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hashBytes) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 algorithm not found", e);
        }
    }
}
