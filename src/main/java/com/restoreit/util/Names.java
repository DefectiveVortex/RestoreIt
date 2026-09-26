package com.restoreit.util;

import org.jetbrains.annotations.Nullable;

import java.util.regex.Pattern;

/**
 * Rules for arena and snapshot names.
 *
 * Names end up in file paths (snapshots/&lt;arena&gt;/&lt;snapshot&gt;.schem) and as YAML keys, so
 * anything with a dot, slash or space either breaks the YAML path or escapes the snapshots folder.
 */
public final class Names {

    public static final int MAX_LENGTH = 32;
    public static final String RULE = "letters, numbers, - and _ only (1-" + MAX_LENGTH + " characters)";

    private static final Pattern VALID = Pattern.compile("[A-Za-z0-9_-]{1," + MAX_LENGTH + "}");

    private Names() {
    }

    public static boolean isValid(@Nullable String name) {
        return name != null && VALID.matcher(name).matches();
    }
}
