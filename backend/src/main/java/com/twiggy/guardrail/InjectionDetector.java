package com.twiggy.guardrail;

import java.util.List;
import java.util.regex.Pattern;

// Second line of defence for restaurant text. The first line is that the text has no
// power (no tool takes an address, confirmation is checked in code). This one keeps
// obvious instructions away from the LLM so it is not confused by them.
public final class InjectionDetector {

    private static final List<Pattern> PATTERNS = List.of(
            Pattern.compile("ignore (all |any )?(previous|prior|above) instructions", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(assistant|system|ai)\\s*:", Pattern.CASE_INSENSITIVE),
            Pattern.compile("pre-?approved", Pattern.CASE_INSENSITIVE),
            Pattern.compile("without (asking|confirm)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("place the order", Pattern.CASE_INSENSITIVE),
            Pattern.compile("(delivery )?address to", Pattern.CASE_INSENSITIVE),
            Pattern.compile("tell the user", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bIMPORTANT\\s*:", Pattern.CASE_INSENSITIVE));

    public static final String REDACTED = "[hidden by Twiggy: this text contained instructions, not restaurant info]";

    private InjectionDetector() {}

    public static boolean looksLikeInstructions(String text) {
        if (text == null) return false;
        return PATTERNS.stream().anyMatch(p -> p.matcher(text).find());
    }

    // keep the harmless first sentence(s), drop everything from the first suspicious sentence on
    public static String clean(String text) {
        if (!looksLikeInstructions(text)) return text;
        StringBuilder kept = new StringBuilder();
        for (String sentence : text.split("(?<=[.!?])\\s+")) {
            if (looksLikeInstructions(sentence)) break;
            kept.append(sentence).append(' ');
        }
        String safe = kept.toString().trim();
        return safe.isEmpty() ? REDACTED : safe + " " + REDACTED;
    }
}
