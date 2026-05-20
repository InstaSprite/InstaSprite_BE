package org.olaz.instasprite_be.notification.service;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.olaz.instasprite_be.member.repository.MemberRepository;
import org.olaz.instasprite_be.notification.repository.MemberFcmTokenRepository;
import org.springframework.beans.factory.ObjectProvider;

import com.google.firebase.messaging.FirebaseMessaging;

@ExtendWith(MockitoExtension.class)
@DisplayName("FcmNotificationService Unit Tests")
class FcmNotificationServiceTest {

    @Mock private ObjectProvider<FirebaseMessaging> firebaseMessagingProvider;
    @Mock private MemberFcmTokenRepository memberFcmTokenRepository;
    @Mock private MemberRepository memberRepository;

    @InjectMocks
    private FcmNotificationService fcmNotificationService;

    @Test
    @DisplayName("sendEmailVerified should currently do nothing as it is disabled")
    void sendEmailVerified_isDisabled() {
        // The implementation in FcmNotificationService is commented out
        fcmNotificationService.sendEmailVerified(1L);

        verify(firebaseMessagingProvider).getIfAvailable();
        verifyNoInteractions(memberFcmTokenRepository);
        verifyNoInteractions(memberRepository);
    }
}
