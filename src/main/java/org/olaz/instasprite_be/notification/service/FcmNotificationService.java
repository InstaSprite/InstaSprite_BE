package org.olaz.instasprite_be.notification.service;

import com.google.firebase.messaging.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.olaz.instasprite_be.member.repository.MemberRepository;
import org.olaz.instasprite_be.notification.dto.NotificationSendDto;
import org.olaz.instasprite_be.notification.repository.MemberFcmTokenRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class FcmNotificationService {

    private final ObjectProvider<FirebaseMessaging> firebaseMessagingProvider;
    private final MemberFcmTokenRepository memberFcmTokenRepository;
    private final MemberRepository memberRepository;

    /**
     * Sends a push notification to all registered FCM tokens of a target user.
     * Gracefully skips if FCM is disabled (i.e., the FirebaseMessaging bean is absent).
     */
    public void sendNotificationByToken(NotificationSendDto dto) {
        FirebaseMessaging messaging = firebaseMessagingProvider.getIfAvailable();
        if (messaging == null) {
            log.debug("FCM sendNotificationByToken skipped: FCM not enabled. targetUserId={}", dto.getTargetUserId());
            return;
        }

        Long targetUserId;
        try {
            targetUserId = Long.parseLong(dto.getTargetUserId());
        } catch (NumberFormatException e) {
            log.warn("FCM sendNotificationByToken skipped: invalid targetUserId='{}'", dto.getTargetUserId());
            return;
        }

        List<String> tokens = memberFcmTokenRepository.findTokensByMemberId(targetUserId);
        if (tokens.isEmpty()) {
            log.debug("FCM sendNotificationByToken skipped: no tokens found for userId={}", targetUserId);
            return;
        }

        MulticastMessage message = MulticastMessage.builder()
                .addAllTokens(tokens)
                .setNotification(Notification.builder()
                        .setTitle(dto.getTitle())
                        .setBody(dto.getBody())
                        .build())
                .setAndroidConfig(AndroidConfig.builder()
                        .setPriority(AndroidConfig.Priority.HIGH)
                        .build())
                .build();

        try {
            BatchResponse response = messaging.sendEachForMulticast(message);
            log.info("FCM sendNotificationByToken: userId={}, success={}, failure={}",
                    targetUserId, response.getSuccessCount(), response.getFailureCount());

            List<SendResponse> responses = response.getResponses();
            for (int i = 0; i < responses.size(); i++) {
                SendResponse r = responses.get(i);
                if (!r.isSuccessful()) {
                    log.warn("FCM failure for token index {}: {}", i, r.getException());
                    cleanupIfUnregistered(targetUserId, tokens.get(i), r.getException());
                }
            }
        } catch (FirebaseMessagingException e) {
            log.error("FCM sendNotificationByToken failed: userId={}", targetUserId, e);
            if (tokens.size() == 1) {
                cleanupIfUnregistered(targetUserId, tokens.get(0), e);
            }
        }
    }

    /**
     * Sends a "your email has been verified" notification to the user's devices.
     * Called via an AFTER_COMMIT event listener so it always runs outside any open transaction.
     */
    @Transactional
    public void sendEmailVerified(Long memberId) {
        FirebaseMessaging messaging = firebaseMessagingProvider.getIfAvailable();
        if (messaging == null) {
            log.debug("FCM sendEmailVerified skipped: FCM not enabled. memberId={}", memberId);
            return;
        }

        List<String> tokens = memberFcmTokenRepository.findTokensByMemberId(memberId);
        if (tokens.isEmpty()) {
            log.debug("FCM sendEmailVerified skipped: no tokens found for memberId={}", memberId);
            return;
        }

        String username = memberRepository.findById(memberId)
                .map(member -> member.getUsername())
                .orElse("unknown");

        MulticastMessage message = MulticastMessage.builder()
                .addAllTokens(tokens)
                .setNotification(Notification.builder()
                        .setTitle("Email verified")
                        .setBody("Your email has been verified.")
                        .build())
                .putData("type", "EMAIL_VERIFIED")
                .putData("memberId", String.valueOf(memberId))
                .putData("username", username)
                .setAndroidConfig(AndroidConfig.builder()
                        .setPriority(AndroidConfig.Priority.HIGH)
                        .build())
                .build();

        try {
            log.info("FCM sendEmailVerified: memberId={}, tokenCount={}", memberId, tokens.size());
            BatchResponse response = messaging.sendEachForMulticast(message);
            List<SendResponse> responses = response.getResponses();

            int successCount = 0;
            int failureCount = 0;
            for (int i = 0; i < responses.size(); i++) {
                SendResponse r = responses.get(i);
                if (r.isSuccessful()) {
                    successCount++;
                } else {
                    failureCount++;
                    log.warn("FCM sendEmailVerified failure: memberId={}, tokenIndex={}, error={}",
                            memberId, i, r.getException());
                    cleanupIfUnregistered(memberId, tokens.get(i), r.getException());
                }
            }
            log.info("FCM sendEmailVerified completed: memberId={}, success={}, failure={}",
                    memberId, successCount, failureCount);
        } catch (FirebaseMessagingException e) {
            log.error("FCM sendEmailVerified failed: memberId={}", memberId, e);
            if (tokens.size() == 1) {
                cleanupIfUnregistered(memberId, tokens.get(0), e);
            }
        }
    }

    /**
     * Removes a stale FCM token from the database when Firebase reports it as UNREGISTERED.
     * Requires a transaction context — callers must be @Transactional (both sendX methods are).
     */
    private void cleanupIfUnregistered(Long memberId, String token, FirebaseMessagingException ex) {
        if (ex == null) return;
        if (ex.getMessagingErrorCode() == MessagingErrorCode.UNREGISTERED) {
            log.info("Removing unregistered FCM token for memberId={}", memberId);
            memberFcmTokenRepository.deleteByMember_IdAndToken(memberId, token);
        }
    }
}
