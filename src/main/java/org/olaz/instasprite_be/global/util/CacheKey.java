package org.olaz.instasprite_be.global.util;

public final class CacheKey {

    private CacheKey() {
        // utility class
    }

    public static final String PUBLIC_FEED = "public_feed";
    public static final String PROFILES = "profiles";
    public static final String FOLLOW_COUNTS = "follow_counts";
    
    // Timeline keys
    public static final String TIMELINE_PREFIX = "timeline:";

    // Auth keys
    public static final String REFRESH_TOKEN_PREFIX = "RT:";

}
