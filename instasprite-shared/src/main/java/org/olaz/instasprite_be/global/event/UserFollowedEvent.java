package org.olaz.instasprite_be.global.event;

public record UserFollowedEvent(
	Long followId,
	Long followerMemberId,
	Long followedMemberId
) {}
