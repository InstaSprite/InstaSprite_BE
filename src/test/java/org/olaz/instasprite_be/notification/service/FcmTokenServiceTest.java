package org.olaz.instasprite_be.notification.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.olaz.instasprite_be.member.entity.Member;
import org.olaz.instasprite_be.member.repository.MemberRepository;
import org.olaz.instasprite_be.notification.entity.MemberFcmToken;
import org.olaz.instasprite_be.notification.repository.MemberFcmTokenRepository;

@ExtendWith(MockitoExtension.class)
@DisplayName("FcmTokenService Unit Tests")
class FcmTokenServiceTest {

    @Mock private MemberRepository memberRepository;
    @Mock private MemberFcmTokenRepository memberFcmTokenRepository;

    @InjectMocks
    private FcmTokenService fcmTokenService;

    @Test
    @DisplayName("upsert should do nothing if token already exists")
    void upsert_alreadyExists_doesNothing() {
        given(memberFcmTokenRepository.existsByMember_IdAndToken(1L, "existing-token")).willReturn(true);

        fcmTokenService.upsert(1L, "  existing-token  ");

        verify(memberRepository, never()).getReferenceById(any());
        verify(memberFcmTokenRepository, never()).save(any());
    }

    @Test
    @DisplayName("upsert should save new token if it does not exist")
    void upsert_new_savesToken() {
        given(memberFcmTokenRepository.existsByMember_IdAndToken(1L, "new-token")).willReturn(false);
        Member mockMember = Member.builder().build();
        given(memberRepository.getReferenceById(1L)).willReturn(mockMember);

        fcmTokenService.upsert(1L, "new-token");

        verify(memberFcmTokenRepository).save(any(MemberFcmToken.class));
    }

    @Test
    @DisplayName("delete should remove the token")
    void delete_success() {
        fcmTokenService.delete(1L, "  token-to-delete  ");

        verify(memberFcmTokenRepository).deleteByMember_IdAndToken(1L, "token-to-delete");
    }
}
