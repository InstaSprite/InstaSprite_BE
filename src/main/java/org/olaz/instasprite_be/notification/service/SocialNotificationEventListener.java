package org.olaz.instasprite_be.notification.service;

import java.util.List;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.olaz.instasprite_be.global.event.CommentLikedEvent;
import org.olaz.instasprite_be.global.event.CommentMentionedEvent;
import org.olaz.instasprite_be.global.event.PostLikedEvent;
import org.olaz.instasprite_be.global.event.PostMentionedEvent;
import org.olaz.instasprite_be.global.event.UserFollowedEvent;
import org.olaz.instasprite_be.member.entity.Member;
import org.olaz.instasprite_be.member.repository.MemberRepository;
import org.olaz.instasprite_be.notification.dto.NotificationSendDto;

@Slf4j
@Component
@RequiredArgsConstructor
public class SocialNotificationEventListener {

    private final FcmNotificationService fcmNotificationService;
    private final MemberRepository memberRepository;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onPostLiked(PostLikedEvent event) {
        if (event.postOwnerMemberId().equals(event.likerMemberId())) return;
        
        memberRepository.findById(event.postOwnerMemberId()).ifPresent(owner -> {
            memberRepository.findById(event.likerMemberId()).ifPresent(liker -> {
                NotificationSendDto dto = NotificationSendDto.builder()
                    .title("New Like")
                    .body(liker.getUsername() + " liked your post.")
                    .targetUserId(String.valueOf(owner.getId()))
                    .build();
                fcmNotificationService.sendNotificationByToken(dto);
            });
        });
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCommentLiked(CommentLikedEvent event) {
        if (event.commentOwnerMemberId().equals(event.likerMemberId())) return;
        
        memberRepository.findById(event.commentOwnerMemberId()).ifPresent(owner -> {
            memberRepository.findById(event.likerMemberId()).ifPresent(liker -> {
                NotificationSendDto dto = NotificationSendDto.builder()
                    .title("New Like")
                    .body(liker.getUsername() + " liked your comment.")
                    .targetUserId(String.valueOf(owner.getId()))
                    .build();
                fcmNotificationService.sendNotificationByToken(dto);
            });
        });
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onUserFollowed(UserFollowedEvent event) {
        memberRepository.findById(event.followedMemberId()).ifPresent(owner -> {
            memberRepository.findById(event.followerMemberId()).ifPresent(follower -> {
                NotificationSendDto dto = NotificationSendDto.builder()
                    .title("New Follower")
                    .body(follower.getUsername() + " started following you.")
                    .targetUserId(String.valueOf(owner.getId()))
                    .build();
                fcmNotificationService.sendNotificationByToken(dto);
            });
        });
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onPostMentioned(PostMentionedEvent event) {
        memberRepository.findById(event.authorId()).ifPresent(author -> {
            List<Member> mentionedMembers = memberRepository.findAllByUsernameIn(event.mentionedUsernames());
            for (Member mentioned : mentionedMembers) {
                if (mentioned.getId().equals(author.getId())) continue;
                NotificationSendDto dto = NotificationSendDto.builder()
                    .title("You were mentioned")
                    .body(author.getUsername() + " mentioned you in a post.")
                    .targetUserId(String.valueOf(mentioned.getId()))
                    .build();
                fcmNotificationService.sendNotificationByToken(dto);
            }
        });
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCommentMentioned(CommentMentionedEvent event) {
        memberRepository.findById(event.authorId()).ifPresent(author -> {
            List<Member> mentionedMembers = memberRepository.findAllByUsernameIn(event.mentionedUsernames());
            for (Member mentioned : mentionedMembers) {
                if (mentioned.getId().equals(author.getId())) continue;
                NotificationSendDto dto = NotificationSendDto.builder()
                    .title("You were mentioned")
                    .body(author.getUsername() + " mentioned you in a comment.")
                    .targetUserId(String.valueOf(mentioned.getId()))
                    .build();
                fcmNotificationService.sendNotificationByToken(dto);
            }
        });
    }
}
