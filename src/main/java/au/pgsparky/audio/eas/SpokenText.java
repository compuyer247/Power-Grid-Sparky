package au.pgsparky.audio.eas;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SpokenText {
    private static final Pattern TIME = Pattern.compile("\\b(\\d{1,2}):(\\d{2})\\s*([AaPp])(?:\\.\\s*[Mm]\\.|[Mm])(?![A-Za-z])");
    private static final Pattern ACRONYM = Pattern.compile("\\b([A-Z]{2,5})\\b");
    private static final String[] ONES = {"zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine",
            "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen"};
    private static final String[] TENS = {"", "", "twenty", "thirty", "forty", "fifty"};

    private static final java.util.Set<String> KEEP = java.util.Set.of("OK");

    public static String of(String text) {
        String s = text;
        s = times(s);

        s = s.replaceAll("(?<=[A-Za-z])'s\\b", "s").replace("'", "");

        s = s.replaceAll("(?<=[A-Za-z])-(?=[A-Za-z])", " ");
        s = acronyms(s);
        return s.replaceAll("\\s+", " ").trim();
    }

    static String times(String s) {
        Matcher m = TIME.matcher(s);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            int hour = Integer.parseInt(m.group(1)), minute = Integer.parseInt(m.group(2));
            String words = number(hour);
            if (minute != 0)
                words += minute < 10 ? " oh " + ONES[minute] : " " + number(minute);
            words += m.group(3).equalsIgnoreCase("a") ? " A M" : " P M";
            m.appendReplacement(out, Matcher.quoteReplacement(words));
        }
        m.appendTail(out);
        return out.toString();
    }

    static String acronyms(String s) {
        Matcher m = ACRONYM.matcher(s);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String word = m.group(1);
            String spoken = KEEP.contains(word) || word.equals("A") ? word : String.join(" ", word.split(""));
            m.appendReplacement(out, Matcher.quoteReplacement(spoken));
        }
        m.appendTail(out);
        return out.toString();
    }

    static String number(int n) {
        if (n < 20)
            return ONES[n];
        return n % 10 == 0 ? TENS[n / 10] : TENS[n / 10] + " " + ONES[n % 10];
    }

    private SpokenText() {}

    public static String[] words(String text) {
        return of(text).toLowerCase(Locale.ROOT).split("[^a-z0-9]+");
    }
}
