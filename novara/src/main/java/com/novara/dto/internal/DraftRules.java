package com.novara.dto.internal;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

final class DraftRules {
    private static final Pattern INVISIBLE = Pattern.compile("[\\p{Cf}\\p{Cc}&&[^\\t\\n\\r]]");
    private static final Pattern SPACES = Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);

    private DraftRules() {}

    static void require(boolean condition, String reason) {
        if (!condition) {
            throw new IllegalArgumentException(reason);
        }
    }

    static String text(String value, int limit, String field) {
        require(value != null && value.length() <= limit && !normalized(value).isBlank()
                && value.indexOf('\0') < 0, "Invalid " + field);
        return value.strip();
    }

    // Compare compatibility forms without rewriting the question displayed to students.
    static String normalized(String value) {
        String canonical = Normalizer.normalize(value, Normalizer.Form.NFKC);
        String visible = INVISIBLE.matcher(canonical).replaceAll("");
        return SPACES.matcher(visible).replaceAll(" ").strip().toLowerCase(Locale.ROOT);
    }

    static <T> List<T> snapshot(List<T> items, int min, int max, String field) {
        require(items != null && items.size() >= min && items.size() <= max
                && items.stream().noneMatch(Objects::isNull), "Invalid " + field);
        return List.copyOf(items);
    }
}
