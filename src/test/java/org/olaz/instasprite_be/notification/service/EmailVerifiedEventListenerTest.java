package org.olaz.instasprite_be.notification.service;

import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.olaz.instasprite_be.global.event.EmailVerifiedEvent;

@ExtendWith(MockitoExtension.class)
@DisplayName("EmailVerifiedEventListener Unit Tests")
class EmailVerifiedEventListenerTest {

    @Mock
    private FcmNotificationService fcmNotificationService;

    @InjectMocks
    private EmailVerifiedEventListener emailVerifiedEventListener;

    @Test
    @DisplayName("should call FcmNotificationService when event is received")
    void onEmailVerified_success() {
        EmailVerifiedEvent event = new EmailVerifiedEvent(1L);

        emailVerifiedEventListener.onEmailVerified(event);

        verify(fcmNotificationService).sendEmailVerified(1L);
    }
}
