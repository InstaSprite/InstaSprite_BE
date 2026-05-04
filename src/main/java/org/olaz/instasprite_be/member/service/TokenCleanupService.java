package org.olaz.instasprite_be.member.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.olaz.instasprite_be.member.repository.RefreshTokenRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Scheduled service to clean up expired refresh tokens from the database.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TokenCleanupService {

    private final RefreshTokenRepository refreshTokenRepository;

    /**
     * Run once every day at 3:00 AM server time to delete expired tokens.
     */
    @Scheduled(cron = "0 0 3 * * ?")
    @Transactional
    public void cleanupExpiredTokens() {
        log.info("Starting cleanup of expired refresh tokens...");
        try {
            refreshTokenRepository.deleteAllExpiredSince(LocalDateTime.now());
            log.info("Finished cleanup of expired refresh tokens.");
        } catch (Exception e) {
            log.error("Error occurred during expired refresh token cleanup", e);
        }
    }
}
