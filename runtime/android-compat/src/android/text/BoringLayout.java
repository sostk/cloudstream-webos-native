// SPDX-License-Identifier: GPL-3.0-or-later
// Signatures follow the Android SDK (android.text.BoringLayout): one line of left-to-right text with no
// paragraph styles, laid out without breaking (LineLayout), ellipsized at the end when asked.
package android.text;

import android.text.style.ParagraphStyle;

public class BoringLayout extends LineLayout implements TextUtils.EllipsizeCallback {
    public static class Metrics extends android.graphics.Paint.FontMetricsInt {
        public int width;

        @Override
        public String toString() {
            return super.toString() + " width=" + width;
        }
    }

    public BoringLayout(CharSequence source, TextPaint paint, int outerwidth, Alignment align, float spacingMult, float spacingAdd,
                        Metrics metrics, boolean includePad) {
        this(source, paint, outerwidth, align, spacingMult, spacingAdd, metrics, includePad, null, outerwidth);
    }

    public BoringLayout(CharSequence source, TextPaint paint, int outerwidth, Alignment align, float spacingMult, float spacingAdd,
                        Metrics metrics, boolean includePad, TextUtils.TruncateAt ellipsize, int ellipsizedWidth) {
        super(source, 0, source.length(), paint, outerwidth, align, TextDirectionHeuristics.LTR, spacingMult, spacingAdd, includePad,
                ellipsize, ellipsizedWidth, 1, null, null, false);
    }

    public BoringLayout(CharSequence source, TextPaint paint, int outerWidth, Alignment align, float spacingMult, float spacingAdd,
                        Metrics metrics, boolean includePad, TextUtils.TruncateAt ellipsize, int ellipsizedWidth, boolean useFallbackLineSpacing) {
        this(source, paint, outerWidth, align, spacingMult, spacingAdd, metrics, includePad, ellipsize, ellipsizedWidth);
    }

    public static BoringLayout make(CharSequence source, TextPaint paint, int outerwidth, Alignment align, float spacingmult,
                                    float spacingadd, Metrics metrics, boolean includepad) {
        return new BoringLayout(source, paint, outerwidth, align, spacingmult, spacingadd, metrics, includepad);
    }

    public static BoringLayout make(CharSequence source, TextPaint paint, int outerwidth, Alignment align, float spacingmult,
                                    float spacingadd, Metrics metrics, boolean includepad, TextUtils.TruncateAt ellipsize, int ellipsizedWidth) {
        return new BoringLayout(source, paint, outerwidth, align, spacingmult, spacingadd, metrics, includepad, ellipsize, ellipsizedWidth);
    }

    public static Metrics isBoring(CharSequence text, TextPaint paint) {
        return isBoring(text, paint, TextDirectionHeuristics.FIRSTSTRONG_LTR, null);
    }

    public static Metrics isBoring(CharSequence text, TextPaint paint, Metrics metrics) {
        return isBoring(text, paint, TextDirectionHeuristics.FIRSTSTRONG_LTR, metrics);
    }

    public static Metrics isBoring(CharSequence text, TextPaint paint, TextDirectionHeuristic textDir, Metrics metrics) {
        return isBoring(text, paint, textDir, false, metrics);
    }

    /** As Android's: null for text with a line break, a tab, right-to-left text or paragraph styles. */
    public static Metrics isBoring(CharSequence text, TextPaint paint, TextDirectionHeuristic textDir, boolean useFallbackLineSpacing, Metrics metrics) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\n' || c == '\t' || (c >= 0x0590 && c <= 0x08ff) || (c >= 0xfb1d && c <= 0xfdff) || (c >= 0xfe70 && c <= 0xfefe)) return null;
            if (Character.isHighSurrogate(c)) {
                int d = Character.getDirectionality(Character.codePointAt(text, i));
                if (d == Character.DIRECTIONALITY_RIGHT_TO_LEFT || d == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC) return null;
            }
        }
        if (textDir != null && textDir.isRtl(text, 0, text.length())) return null;
        if (text instanceof Spanned && ((Spanned) text).getSpans(0, text.length(), ParagraphStyle.class).length > 0) return null;
        Metrics fm = metrics != null ? metrics : new Metrics();
        paint.getFontMetricsInt(fm);
        fm.width = (int) Math.ceil(new StaticLayout(text, paint, Integer.MAX_VALUE / 2, Alignment.ALIGN_NORMAL, 1f, 0f, false).getLineWidth(0));
        return fm;
    }

    public BoringLayout replaceOrMake(CharSequence source, TextPaint paint, int outerwidth, Alignment align, float spacingMult,
                                      float spacingAdd, Metrics metrics, boolean includePad) {
        return make(source, paint, outerwidth, align, spacingMult, spacingAdd, metrics, includePad);
    }

    public BoringLayout replaceOrMake(CharSequence source, TextPaint paint, int outerWidth, Alignment align, float spacingMult,
                                      float spacingAdd, Metrics metrics, boolean includePad, TextUtils.TruncateAt ellipsize, int ellipsizedWidth) {
        return make(source, paint, outerWidth, align, spacingMult, spacingAdd, metrics, includePad, ellipsize, ellipsizedWidth);
    }

    @Override
    public void ellipsized(int start, int end) {}
}
