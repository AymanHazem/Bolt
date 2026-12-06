package com.bolt.util;

import java.util.Set;
import java.util.regex.Pattern;

/**
 * Application-wide constants to avoid duplication and magic numbers
 */
public final class CacheConstants {
    public static final String URL_CACHE_PREFIX = "url:";
    public static final String QR_CACHE_PREFIX = "qr:";

    // Valid custom alias format (3-30 alphanumeric, hyphen, or underscore characters)
    public static final Pattern ALIAS_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]{3,30}$");

    // Reserved aliases that cannot be used
    public static final Set<String> RESERVED_ALIASES = Set.of(
            "urls", "error", "api", "admin", "health", "login", "register",
            "docs", "static", "assets", "favicon", "qr", "info", "availability"
    );
    
    // Charset for generating random aliases
    public static final String ALIAS_CHARSET = 
            "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    
    private CacheConstants() {
        // Prevent instantiation
    }
}

