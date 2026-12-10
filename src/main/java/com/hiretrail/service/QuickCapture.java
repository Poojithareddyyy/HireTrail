package com.hiretrail.service;

import com.hiretrail.dto.Views;
import com.hiretrail.entity.*;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.function.Function;
import java.util.regex.*;
import org.springframework.stereotype.Service;

@Service
public class QuickCapture {
    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.MULTILINE | Pattern.UNICODE_CASE;
    private static final Pattern POSITION = Pattern.compile(
        "\\b(?:shortlisted for|applied for|application for|position of|interview for|offer for)\\s+(?:the\\s+)?"
        + "([\\p{L}\\p{N}][\\p{L}\\p{N} &'’()/+,-]{1,149}?)\\s+(?:role\\s+)?(?:at|with)\\s+"
        + "([\\p{L}\\p{N}][\\p{L}\\p{N} &'’()/+,-]{0,149}?)(?=[.!?\\n;]|\\s+on\\s+\\d|$)", FLAGS);
    private static final Pattern COMPANY = Pattern.compile("^\\s*(?:company|employer)\\s*:\\s*([^\\r\\n]{1,150})$", FLAGS);
    private static final Pattern ROLE = Pattern.compile("^\\s*(?:role|job title|position)\\s*:\\s*([^\\r\\n]{1,150})$", FLAGS);
    private static final Pattern DATE = Pattern.compile("\\b(\\d{4}-\\d{2}-\\d{2}|\\d{1,2}\\s+[A-Za-z]{3,9}\\s+\\d{4}|"
        + "[A-Za-z]{3,9}\\s+\\d{1,2},\\s*\\d{4})\\b", FLAGS);
    private static final Pattern NUMERIC_DATE = Pattern.compile("\\b\\d{1,2}/\\d{1,2}/\\d{2,4}\\b");
    private static final Pattern TIME = Pattern.compile("\\b(\\d{1,2}:\\d{2}(?:[ \\t]*(?:AM|PM))?|\\d{1,2}[ \\t]*(?:AM|PM))\\b", FLAGS);

    public Views.CapturePreview preview(String text) {
        Map<String, String> indicators = new LinkedHashMap<>();
        Set<String> companies = matches(COMPANY, text, 1);
        Set<String> roles = matches(ROLE, text, 1);
        var phrases = POSITION.matcher(text);
        while (phrases.find()) {
            roles.add(phrases.group(1).strip());
            companies.add(phrases.group(2).strip());
        }
        String company = one("company", companies, indicators);
        String role = one("role", roles, indicators);
        Set<Stage> statuses = new LinkedHashSet<>();
        add(text, "\\b(?:you (?:have been |were |are )?shortlisted|shortlisted for|status:\\s*shortlisted)\\b", Stage.SHORTLISTED, statuses);
        add(text, "\\b(?:we(?:'re| are) unable to (?:proceed|move forward)|application (?:was|has been) rejected|status:\\s*rejected)\\b",
            Stage.REJECTED, statuses);
        add(text, "\\b(?:pleased to offer you|offer of employment|status:\\s*offer received)\\b", Stage.OFFER_RECEIVED, statuses);
        add(text, "\\b(?:please complete (?:the |an )?(?:online )?assessment|status:\\s*assessment)\\b", Stage.ASSESSMENT, statuses);
        add(text, "\\b(?:thank you for applying|we received your application|status:\\s*applied)\\b", Stage.APPLIED, statuses);
        Stage status = one("status", statuses, indicators);
        Set<Source> sources = new LinkedHashSet<>();
        add(text, "\\b(?:via|source:)\\s*LinkedIn\\b", Source.LINKEDIN, sources);
        add(text, "\\b(?:via|source:)\\s*(?:a\\s+)?referral\\b", Source.REFERRAL, sources);
        add(text, "\\b(?:via|source:)\\s*(?:the\\s+)?company (?:website|careers site)\\b", Source.COMPANY_WEBSITE, sources);
        add(text, "\\b(?:via|source:)\\s*campus\\b", Source.CAMPUS, sources);
        Source source = one("source", sources, indicators);
        // Date and time are only read from lines mentioning an interview or explicitly labeled.
        String schedule = text.lines().filter(line -> Pattern.compile("\\binterview\\b|^\\s*(?:date|time)\\s*:", FLAGS)
            .matcher(line).find()).reduce("", (a, b) -> a + "\n" + b);
        LocalDate date = oneParsed("interviewDate", matches(DATE, schedule, 1), QuickCapture::date, indicators);
        if (NUMERIC_DATE.matcher(schedule).find()) {
            date = null;
            indicators.put("interviewDate", "Ambiguous numeric date. Enter the date yourself.");
        }
        LocalTime time = oneParsed("interviewTime", matches(TIME, schedule, 1), QuickCapture::time, indicators);
        if (Pattern.compile("\\b(?:UTC|GMT|IST|PST|PDT|EST|EDT|CET|CEST|BST|ET|PT)\\b|[+-]\\d{2}:?\\d{2}", FLAGS)
            .matcher(schedule).find()) {
            time = null;
            indicators.put("interviewTime", "A time zone was mentioned. Enter the time in your profile time zone.");
        }
        return new Views.CapturePreview(company, role, status, date, time, source, indicators);
    }

    private static Set<String> matches(Pattern pattern, String text, int group) {
        Set<String> found = new LinkedHashSet<>();
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            String value = matcher.group(group).strip();
            if (!value.isBlank() && found.stream().noneMatch(value::equalsIgnoreCase)) found.add(value);
        }
        return found;
    }

    private static <T> void add(String text, String regex, T value, Set<T> found) {
        if (Pattern.compile(regex, FLAGS).matcher(text).find()) found.add(value);
    }

    private static <T> T one(String field, Set<T> options, Map<String, String> indicators) {
        if (options.size() == 1) return options.iterator().next();
        indicators.put(field, options.isEmpty() ? "Missing or unrecognized" : "Multiple possible values");
        return null;
    }

    private static <T> T oneParsed(String field, Set<String> candidates, Function<String, T> parser,
                                   Map<String, String> indicators) {
        Set<T> values = new LinkedHashSet<>();
        for (String value : candidates) {
            T parsed = parser.apply(value);
            if (parsed == null) {
                indicators.put(field, "Invalid date or time. Review the original text.");
                return null;
            }
            values.add(parsed);
        }
        return one(field, values, indicators);
    }

    private static LocalDate date(String value) {
        for (String pattern : List.of("uuuu-MM-dd", "d MMMM uuuu", "d MMM uuuu", "MMMM d, uuuu", "MMM d, uuuu")) {
            try {
                return LocalDate.parse(value.replaceAll("\\s+", " ").replaceAll(",\\s*", ", "), formatter(pattern));
            } catch (DateTimeParseException ignored) {
                // Try the next supported format.
            }
        }
        return null;
    }

    private static LocalTime time(String value) {
        String clean = value.toUpperCase(Locale.ROOT).replaceAll("\\s+", "").replaceFirst("(AM|PM)$", " $1");
        for (String pattern : List.of("h:mm a", "h a", "H:mm")) {
            try {
                return LocalTime.parse(clean, formatter(pattern));
            } catch (DateTimeParseException ignored) {
                // Try the next supported format.
            }
        }
        return null;
    }

    private static DateTimeFormatter formatter(String pattern) {
        return new DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern(pattern)
            .toFormatter(Locale.ENGLISH).withResolverStyle(ResolverStyle.STRICT);
    }
}
