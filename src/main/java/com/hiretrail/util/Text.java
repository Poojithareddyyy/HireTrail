package com.hiretrail.util;

import java.net.URI;
import java.text.Normalizer;
import java.util.Locale;
import com.hiretrail.exception.Problem;

public final class Text {
    private Text() {}

    public static String clean(String input) {
        return input == null || input.isBlank() ? null : input.strip();
    }

    public static String normalized(String input) {
        return Normalizer.normalize(input, Normalizer.Form.NFKC).strip()
            .replaceAll("(?U)\\s+", " ").toLowerCase(Locale.ROOT);
    }

    public static String email(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    public static String like(String input) {
        return "%" + input.strip().toLowerCase(Locale.ROOT)
            .replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }

    public static String webUrl(String input) {
        String value = clean(input);
        if (value == null) return null;
        try {
            URI uri = URI.create(value);
            if (uri.getHost() != null && ("http".equalsIgnoreCase(uri.getScheme())
                || "https".equalsIgnoreCase(uri.getScheme()))) return value;
        } catch (IllegalArgumentException ignored) {
            // Return the same validation error for every malformed URL.
        }
        throw Problem.field("jobUrl", "Enter an HTTP or HTTPS URL.");
    }
}
