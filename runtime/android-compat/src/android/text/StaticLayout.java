// SPDX-License-Identifier: GPL-3.0-or-later
// Signatures follow the Android SDK (android.text.StaticLayout); lines are broken by LineLayout.
package android.text;

public class StaticLayout extends LineLayout {
    public StaticLayout(CharSequence source, TextPaint paint, int width, Alignment align, float spacingmult, float spacingadd, boolean includepad) {
        this(source, 0, source.length(), paint, width, align, spacingmult, spacingadd, includepad);
    }

    public StaticLayout(CharSequence source, int bufstart, int bufend, TextPaint paint, int outerwidth, Alignment align,
                        float spacingmult, float spacingadd, boolean includepad) {
        this(source, bufstart, bufend, paint, outerwidth, align, spacingmult, spacingadd, includepad, null, 0);
    }

    public StaticLayout(CharSequence source, int bufstart, int bufend, TextPaint paint, int outerwidth, Alignment align,
                        float spacingmult, float spacingadd, boolean includepad, TextUtils.TruncateAt ellipsize, int ellipsizedWidth) {
        this(Builder.obtain(source, bufstart, bufend, paint, outerwidth).setAlignment(align).setLineSpacing(spacingadd, spacingmult)
                .setIncludePad(includepad).setEllipsize(ellipsize).setEllipsizedWidth(ellipsizedWidth));
    }

    private StaticLayout(Builder b) {
        super(b.text, b.start, b.end, b.paint, b.width, b.alignment, b.textDir, b.spacingMult, b.spacingAdd, b.includePad,
                b.ellipsize, b.ellipsizedWidth, b.ellipsize == null ? b.maxLines : b.maxLines, b.leftIndents, b.rightIndents, true);
    }

    public static final class Builder {
        private CharSequence text;
        private int start, end, width, ellipsizedWidth, maxLines = Integer.MAX_VALUE;
        private TextPaint paint;
        private Alignment alignment = Alignment.ALIGN_NORMAL;
        private TextDirectionHeuristic textDir = TextDirectionHeuristics.FIRSTSTRONG_LTR;
        private float spacingMult = 1f, spacingAdd;
        private boolean includePad = true;
        private TextUtils.TruncateAt ellipsize;
        private int[] leftIndents, rightIndents;

        private Builder() {}

        public static Builder obtain(CharSequence source, int start, int end, TextPaint paint, int width) {
            Builder b = new Builder();
            b.text = source;
            b.start = start;
            b.end = end;
            b.paint = paint;
            b.width = width;
            b.ellipsizedWidth = width;
            return b;
        }

        public Builder setText(CharSequence source) { return setText(source, 0, source.length()); }
        public Builder setText(CharSequence source, int start, int end) { text = source; this.start = start; this.end = end; return this; }
        public Builder setPaint(TextPaint paint) { this.paint = paint; return this; }
        public Builder setWidth(int width) { this.width = width; if (ellipsize == null) ellipsizedWidth = width; return this; }
        public Builder setAlignment(Alignment alignment) { this.alignment = alignment == null ? Alignment.ALIGN_NORMAL : alignment; return this; }
        public Builder setTextDirection(TextDirectionHeuristic textDir) { this.textDir = textDir; return this; }
        public Builder setLineSpacing(float spacingAdd, float spacingMult) { this.spacingAdd = spacingAdd; this.spacingMult = spacingMult; return this; }
        public Builder setIncludePad(boolean includePad) { this.includePad = includePad; return this; }
        public Builder setFallbackLineSpacing(boolean useLineSpacingFromFallbacks) { return this; }
        public Builder setUseLineSpacingFromFallbacks(boolean useLineSpacingFromFallbacks) { return this; }
        public Builder setEllipsizedWidth(int ellipsizedWidth) { this.ellipsizedWidth = ellipsizedWidth; return this; }
        public Builder setEllipsize(TextUtils.TruncateAt ellipsize) { this.ellipsize = ellipsize; return this; }
        public Builder setMaxLines(int maxLines) { this.maxLines = maxLines; return this; }
        public Builder setBreakStrategy(int breakStrategy) { return this; }
        public Builder setHyphenationFrequency(int hyphenationFrequency) { return this; }
        public Builder setIndents(int[] leftIndents, int[] rightIndents) { this.leftIndents = leftIndents; this.rightIndents = rightIndents; return this; }
        public Builder setJustificationMode(int justificationMode) { return this; }
        public Builder setLineBreakConfig(android.graphics.text.LineBreakConfig lineBreakConfig) { return this; }
        public Builder setUseBoundsForWidth(boolean useBoundsForWidth) { return this; }
        public Builder setShiftDrawingOffsetForStartOverhang(boolean shift) { return this; }
        public Builder setMinimumFontMetrics(android.graphics.Paint.FontMetrics minimumFontMetrics) { return this; }

        public StaticLayout build() {
            if (paint == null) throw new NullPointerException("paint");
            return new StaticLayout(this);
        }
    }
}
