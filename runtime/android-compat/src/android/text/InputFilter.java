// SPDX-License-Identifier: GPL-3.0-or-later
// Signatures follow the Android SDK (android.text.InputFilter).
package android.text;

public interface InputFilter {
    /** The replacement for source[start, end) going into dest[dstart, dend), or null to keep it. */
    CharSequence filter(CharSequence source, int start, int end, Spanned dest, int dstart, int dend);

    class AllCaps implements InputFilter {
        private final java.util.Locale locale;

        public AllCaps() {
            this(java.util.Locale.getDefault());
        }

        public AllCaps(java.util.Locale locale) {
            this.locale = locale;
        }

        @Override
        public CharSequence filter(CharSequence source, int start, int end, Spanned dest, int dstart, int dend) {
            String in = source.subSequence(start, end).toString();
            String up = in.toUpperCase(locale);
            return up.equals(in) ? null : up;
        }
    }

    class LengthFilter implements InputFilter {
        private final int max;

        public LengthFilter(int max) {
            this.max = max;
        }

        public int getMax() {
            return max;
        }

        @Override
        public CharSequence filter(CharSequence source, int start, int end, Spanned dest, int dstart, int dend) {
            int keep = max - (dest.length() - (dend - dstart));
            if (keep <= 0) return "";
            if (keep >= end - start) return null;
            keep += start;
            if (Character.isHighSurrogate(source.charAt(keep - 1)) && --keep == start) return "";
            return source.subSequence(start, keep);
        }
    }
}
