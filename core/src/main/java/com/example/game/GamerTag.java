package com.example.game;

import java.util.Locale;
import java.util.regex.Pattern;

/** Shared client-side validation for the locally saved online display name. */
public final class GamerTag {
    private static final Pattern VALID = Pattern.compile("[A-Za-z0-9_]{3,16}");
    private static final Pattern RESERVED = Pattern.compile("(?i)(player|opponent|admin|moderator|shadowstick|system|server)");

    private GamerTag() { }

    public static String normalize(String value) {
        return value == null ? "" : value.trim();
    }

    public static String validationError(String value) {
        String tag = normalize(value);
        if (tag.length() < 3 || tag.length() > 16) return "Gamer tags must be 3–16 characters.";
        if (!VALID.matcher(tag).matches()) return "Use letters, numbers, and underscores only.";
        if (RESERVED.matcher(tag).matches()) return "That gamer tag is reserved. Choose another.";
        return "";
    }

    public static String comparisonKey(String value) {
        return normalize(value).toLowerCase(Locale.ROOT);
    }
}
