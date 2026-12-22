// SPDX-License-Identifier: GPL-3.0-or-later
// As Android's (android.text.TextDirectionHeuristics): the first strong directional character decides,
// else the default; ANYRTL is right-to-left if any strong character is.
package android.text;

public final class TextDirectionHeuristics {
    public static final TextDirectionHeuristic LTR = new Fixed(false);
    public static final TextDirectionHeuristic RTL = new Fixed(true);
    public static final TextDirectionHeuristic FIRSTSTRONG_LTR = new FirstStrong(false);
    public static final TextDirectionHeuristic FIRSTSTRONG_RTL = new FirstStrong(true);
    public static final TextDirectionHeuristic ANYRTL_LTR = new AnyRtl();
    public static final TextDirectionHeuristic LOCALE = new FirstStrong(false);

    private TextDirectionHeuristics() {}

    private static int strong(int cp) {
        switch (Character.getDirectionality(cp)) {
            case Character.DIRECTIONALITY_LEFT_TO_RIGHT: return 0;
            case Character.DIRECTIONALITY_RIGHT_TO_LEFT:
            case Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC: return 1;
            default: return -1;
        }
    }

    private abstract static class Base implements TextDirectionHeuristic {
        @Override public boolean isRtl(char[] array, int start, int count) {
            return isRtl(java.nio.CharBuffer.wrap(array), start, count);
        }
    }

    private static final class Fixed extends Base {
        private final boolean rtl;
        Fixed(boolean rtl) { this.rtl = rtl; }
        @Override public boolean isRtl(CharSequence cs, int start, int count) { return rtl; }
    }

    private static final class FirstStrong extends Base {
        private final boolean fallback;
        FirstStrong(boolean fallback) { this.fallback = fallback; }
        @Override public boolean isRtl(CharSequence cs, int start, int count) {
            for (int i = start; i < start + count; ) {
                int cp = Character.codePointAt(cs, i);
                int s = strong(cp);
                if (s >= 0) return s == 1;
                i += Character.charCount(cp);
            }
            return fallback;
        }
    }

    private static final class AnyRtl extends Base {
        @Override public boolean isRtl(CharSequence cs, int start, int count) {
            for (int i = start; i < start + count; ) {
                int cp = Character.codePointAt(cs, i);
                if (strong(cp) == 1) return true;
                i += Character.charCount(cp);
            }
            return false;
        }
    }
}
