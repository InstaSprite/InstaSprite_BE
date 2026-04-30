package org.olaz.instasprite_be.global.util.ratelimit;

import java.time.Duration;

public final class RateLimitPolicy {
    private RateLimitPolicy() {}

    // Auth
    public static final long LOGIN_CAPACITY = 5;
    public static final Duration LOGIN_REFILL = Duration.ofMinutes(5);

    public static final long GOOGLE_LOGIN_CAPACITY = 10;
    public static final Duration GOOGLE_LOGIN_REFILL = Duration.ofMinutes(5);

    // OTP / 2FA
    public static final long OTP_CAPACITY = 10;
    public static final Duration OTP_REFILL = Duration.ofMinutes(5);

    // Password Reset
    public static final long PASSWORD_RESET_CAPACITY = 3;
    public static final Duration PASSWORD_RESET_REFILL = Duration.ofMinutes(15);

    // Email Verification Resend
    public static final long EMAIL_RESEND_CAPACITY = 1;
    public static final Duration EMAIL_RESEND_REFILL = Duration.ofMinutes(1);

    // Post Upload
    public static final long POST_UPLOAD_CAPACITY = 10;
    public static final Duration POST_UPLOAD_REFILL = Duration.ofHours(1);

    // Post / Comment Like
    public static final long LIKE_CAPACITY = 60;
    public static final Duration LIKE_REFILL = Duration.ofMinutes(1);

    // Comment Create
    public static final long COMMENT_CREATE_CAPACITY = 30;
    public static final Duration COMMENT_CREATE_REFILL = Duration.ofMinutes(1);

    // Follow / Unfollow
    public static final long FOLLOW_CAPACITY = 60;
    public static final Duration FOLLOW_REFILL = Duration.ofHours(1);

    // Search
    public static final long SEARCH_CAPACITY = 30;
    public static final Duration SEARCH_REFILL = Duration.ofMinutes(1);
}


