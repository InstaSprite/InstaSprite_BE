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
import org.olaz.instasprite_be.global.event.CommentCreatedEvent;
import org.olaz.instasprite_be.member.entity.Member;
import org.olaz.instasprite_be.member.repository.MemberRepository;
import org.olaz.instasprite_be.notification.dto.NotificationSendDto;

@Slf4j
@Component
@RequiredArgsConstructor
public class SocialNotificationEventListener {

    private final FcmNotificationService fcmNotificationService;
    private final MemberRepository memberRepository;
    private final NotificationService notificationService;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCommentCreated(CommentCreatedEvent event) {
        memberRepository.findById(event.commenterMemberId()).ifPresent(commenter -> {
            String title = "New Comment";
            String body = commenter.getUsername() + " commented: " + event.content();
            
            // Notify Post Owner
            if (!event.postOwnerMemberId().equals(event.commenterMemberId())) {
                memberRepository.findById(event.postOwnerMemberId()).ifPresent(postOwner -> {
                    notificationService.saveNotification(
                        postOwner.getId(), commenter.getId(), title, body, 
                        org.olaz.instasprite_be.notification.entity.NotificationType.COMMENT, 
                        String.valueOf(event.postId())
                    );
                    
                    NotificationSendDto dto = NotificationSendDto.builder()
                        .title(title)
                        .body(body)
                        .targetUserId(String.valueOf(postOwner.getId()))
                        .build();
                    fcmNotificationService.sendNotificationByToken(dto);
                });
            }

            // Notify Parent Comment Owner (if it's a reply and distinct from commenter and post owner)
            if (event.parentCommentOwnerId() != null 
                && !event.parentCommentOwnerId().equals(event.commenterMemberId())
                && !event.parentCommentOwnerId().equals(event.postOwnerMemberId())) {
                memberRepository.findById(event.parentCommentOwnerId()).ifPresent(parentOwner -> {
                    notificationService.saveNotification(
                        parentOwner.getId(), commenter.getId(), title, body, 
                        org.olaz.instasprite_be.notification.entity.NotificationType.COMMENT, 
                        String.valueOf(event.postId())
                    );
                    
                    NotificationSendDto dto = NotificationSendDto.builder()
                        .title(title)
                        .body(body)
                        .targetUserId(String.valueOf(parentOwner.getId()))
                        .build();
                    fcmNotificationService.sendNotificationByToken(dto);
                });
            }
        });
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onPostLiked(PostLikedEvent event) {
        if (event.postOwnerMemberId().equals(event.likerMemberId())) return;
        
        memberRepository.findById(event.postOwnerMemberId()).ifPresent(owner -> {
            memberRepository.findById(event.likerMemberId()).ifPresent(liker -> {
                String title = "New Like";
                String body = liker.getUsername() + " liked your post.";
                
                notificationService.saveNotification(
                    owner.getId(), liker.getId(), title, body, 
                    org.olaz.instasprite_be.notification.entity.NotificationType.LIKE, 
                    String.valueOf(event.postId())
                );
                
                NotificationSendDto dto = NotificationSendDto.builder()
                    .title(title)
                    .body(body)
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
                String title = "New Like";
                String body = liker.getUsername() + " liked your comment.";
                
                notificationService.saveNotification(
                    owner.getId(), liker.getId(), title, body, 
                    org.olaz.instasprite_be.notification.entity.NotificationType.LIKE, 
                    String.valueOf(event.commentId())
                );

                NotificationSendDto dto = NotificationSendDto.builder()
                    .title(title)
                    .body(body)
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
                String title = "New Follower";
                String body = follower.getUsername() + " started following you.";
                
                notificationService.saveNotification(
                    owner.getId(), follower.getId(), title, body, 
                    org.olaz.instasprite_be.notification.entity.NotificationType.FOLLOW, 
                    String.valueOf(follower.getId())
                );

                NotificationSendDto dto = NotificationSendDto.builder()
                    .title(title)
                    .body(body)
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
                
                String title = "You were mentioned";
                String body = author.getUsername() + " mentioned you in a post.";
                
                notificationService.saveNotification(
                    mentioned.getId(), author.getId(), title, body, 
                    org.olaz.instasprite_be.notification.entity.NotificationType.MENTION, 
                    String.valueOf(event.postId())
                );

                NotificationSendDto dto = NotificationSendDto.builder()
                    .title(title)
                    .body(body)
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
                
                String title = "You were mentioned";
                String body = author.getUsername() + " mentioned you in a comment.";
                
                notificationService.saveNotification(
                    mentioned.getId(), author.getId(), title, body, 
                    org.olaz.instasprite_be.notification.entity.NotificationType.MENTION, 
                    String.valueOf(event.commentId())
                );

                NotificationSendDto dto = NotificationSendDto.builder()
                    .title(title)
                    .body(body)
                    .targetUserId(String.valueOf(mentioned.getId()))
                    .build();
                fcmNotificationService.sendNotificationByToken(dto);
            }
        });
    }
}
