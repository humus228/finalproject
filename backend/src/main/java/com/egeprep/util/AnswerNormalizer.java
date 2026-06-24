package com.egeprep.util;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class AnswerNormalizer {

    private static final Pattern LETTER_PAIR = Pattern.compile("([а-яё])\\s*[—–\\-]\\s*(\\d+)", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private AnswerNormalizer() {
    }

    public static String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        String s = raw.trim().toLowerCase(Locale.ROOT);
        s = s.replace('–', '-').replace('—', '-');
        s = s.replaceAll("\\s+", " ");
        return s;
    }

    public static boolean matches(String userAnswer, String expectedAnswer) {
        String user = normalize(userAnswer);
        String expected = normalize(expectedAnswer);
        if (user.isEmpty() || expected.isEmpty()) {
            return false;
        }
        if (user.equals(expected)) {
            return true;
        }

        String userDigits = digitsOnly(user);
        String expectedDigits = digitsOnly(expected);
        if (!userDigits.isEmpty() && userDigits.equals(expectedDigits)) {
            return true;
        }

        String userPairs = pairsKey(user);
        String expectedPairs = pairsKey(expected);
        return !userPairs.isEmpty() && userPairs.equals(expectedPairs);
    }

    private static String digitsOnly(String value) {
        return value.replaceAll("\\D", "");
    }

    private static String pairsKey(String value) {
        Matcher matcher = LETTER_PAIR.matcher(value);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            sb.append(matcher.group(1).toLowerCase(Locale.ROOT)).append(matcher.group(2));
        }
        return sb.toString();
    }
}
