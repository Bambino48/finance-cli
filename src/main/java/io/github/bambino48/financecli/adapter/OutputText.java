package io.github.bambino48.financecli.adapter;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Keeps user-derived fields on one logical output line. */
public final class OutputText {
    private static final Pattern CONTROLS = Pattern.compile("[\\p{Cc}\\p{Cf}\\p{Zl}\\p{Zp}]");

    private OutputText() {}

    public static String replaceControls(String value, char replacement) {
        return CONTROLS.matcher(value).replaceAll(Matcher.quoteReplacement(Character.toString(replacement)));
    }

    public static boolean containsControls(String value) {
        return CONTROLS.matcher(value).find();
    }
}
