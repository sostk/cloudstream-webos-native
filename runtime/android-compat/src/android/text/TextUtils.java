// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

public class TextUtils {
    private TextUtils() {}

    private static final java.util.Set<String> RTL_LANGUAGES = new java.util.HashSet<>(java.util.Arrays.asList(
            "ar", "fa", "he", "iw", "ur", "yi", "ji", "ps", "sd", "ug", "dv", "ckb", "ku"));

    /** View.LAYOUT_DIRECTION_RTL (1) for right-to-left languages, else LTR (0); by language, as no ICU is here. */
    public static int getLayoutDirectionFromLocale(java.util.Locale locale) {
        if (locale == null || locale.getLanguage().isEmpty()) return 0;
        String script = locale.getScript();
        if ("Arab".equals(script) || "Hebr".equals(script)) return 1;
        if (!script.isEmpty()) return 0;
        return RTL_LANGUAGES.contains(locale.getLanguage()) ? 1 : 0;
    }

    public enum TruncateAt { START, MIDDLE, END, MARQUEE }

    public interface EllipsizeCallback {
        void ellipsized(int start, int end);
    }

    public static final int CAP_MODE_CHARACTERS = 0x1000, CAP_MODE_WORDS = 0x2000, CAP_MODE_SENTENCES = 0x4000;

    /** As Android's: which capitalization applies at offset `off` (for the on-screen keyboard). */
    public static int getCapsMode(CharSequence cs, int off, int reqModes) {
        if (off < 0) return 0;
        int mode = reqModes & CAP_MODE_CHARACTERS;
        if ((reqModes & (CAP_MODE_WORDS | CAP_MODE_SENTENCES)) == 0) return mode;
        int i = off;
        while (i > 0 && "\"'(".indexOf(cs.charAt(i - 1)) >= 0) i--;
        int j = i;
        while (j > 0 && Character.isWhitespace(cs.charAt(j - 1))) j--;
        if (j == 0 || cs.charAt(j - 1) == '\n') return mode | (reqModes & (CAP_MODE_WORDS | CAP_MODE_SENTENCES));
        if ((reqModes & CAP_MODE_WORDS) != 0 && i != j) mode |= CAP_MODE_WORDS;
        if ((reqModes & CAP_MODE_SENTENCES) != 0 && i != j) {
            char c = cs.charAt(j - 1);
            if (c == '.' || c == '?' || c == '!') mode |= CAP_MODE_SENTENCES;
        }
        return mode;
    }

    public static CharSequence concat(CharSequence... text) {
        if (text.length == 0) return "";
        if (text.length == 1) return text[0];
        boolean spanned = false;
        for (CharSequence t : text) if (t instanceof Spanned) spanned = true;
        if (!spanned) {
            StringBuilder sb = new StringBuilder();
            for (CharSequence t : text) sb.append(t);
            return sb.toString();
        }
        SpannableStringBuilder ssb = new SpannableStringBuilder();
        for (CharSequence t : text) ssb.append(t == null ? "null" : t);
        return new SpannedString(ssb);
    }

    public static void getChars(CharSequence s, int start, int end, char[] dest, int destoff) {
        if (s instanceof String) {
            ((String) s).getChars(start, end, dest, destoff);
        } else if (s instanceof GetChars) {
            ((GetChars) s).getChars(start, end, dest, destoff);
        } else {
            for (int i = start; i < end; i++) dest[destoff++] = s.charAt(i);
        }
    }

    public static int getTrimmedLength(CharSequence s) {
        int len = s.length(), start = 0;
        while (start < len && s.charAt(start) <= ' ') start++;
        int end = len;
        while (end > start && s.charAt(end - 1) <= ' ') end--;
        return end - start;
    }

    public static String htmlEncode(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '<': sb.append("&lt;"); break;
                case '>': sb.append("&gt;"); break;
                case '&': sb.append("&amp;"); break;
                case '\'': sb.append("&#39;"); break;
                case '"': sb.append("&quot;"); break;
                default: sb.append(c);
            }
        }
        return sb.toString();
    }

    public static int indexOf(CharSequence s, char ch) {
        return indexOf(s, ch, 0, s.length());
    }

    public static int indexOf(CharSequence s, char ch, int start) {
        return indexOf(s, ch, start, s.length());
    }

    public static int indexOf(CharSequence s, char ch, int start, int end) {
        for (int i = Math.max(0, start); i < end; i++) if (s.charAt(i) == ch) return i;
        return -1;
    }

    public static boolean isDigitsOnly(CharSequence str) {
        for (int i = 0; i < str.length(); ) {
            int cp = Character.codePointAt(str, i);
            if (!Character.isDigit(cp)) return false;
            i += Character.charCount(cp);
        }
        return true;
    }

    public static boolean isEmpty(CharSequence s) {
        return s == null || s.length() == 0;
    }

    public static boolean equals(CharSequence a, CharSequence b) {
        if (a == b) return true;
        if (a == null || b == null || a.length() != b.length()) return false;
        return a.toString().equals(b.toString());
    }

    public static String join(CharSequence delimiter, Iterable<?> tokens) {
        StringBuilder sb = new StringBuilder();
        for (Object t : tokens) {
            if (sb.length() > 0) sb.append(delimiter);
            sb.append(t);
        }
        return sb.toString();
    }

    public static String join(CharSequence delimiter, Object[] tokens) {
        return join(delimiter, java.util.Arrays.asList(tokens));
    }
}
