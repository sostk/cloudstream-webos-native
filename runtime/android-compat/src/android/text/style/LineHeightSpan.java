// SPDX-License-Identifier: GPL-3.0-or-later
// Signatures follow the Android SDK (android.text.style).
package android.text.style;

public interface LineHeightSpan extends ParagraphStyle, WrapTogetherSpan {
    void chooseHeight(CharSequence text, int start, int end, int spanstartv, int lineHeight, android.graphics.Paint.FontMetricsInt fm);

    interface WithDensity extends LineHeightSpan {
        void chooseHeight(CharSequence text, int start, int end, int spanstartv, int lineHeight, android.graphics.Paint.FontMetricsInt fm, android.text.TextPaint paint);
    }

    class Standard implements LineHeightSpan {
        private final int height;

        public Standard(int height) {
            if (height <= 0) throw new IllegalArgumentException("Height:" + height + "must be positive");
            this.height = height;
        }

        public int getHeight() {
            return height;
        }

        @Override
        public void chooseHeight(CharSequence text, int start, int end, int spanstartv, int lineHeight, android.graphics.Paint.FontMetricsInt fm) {
            int original = fm.descent - fm.ascent;
            if (original <= 0) return;
            float ratio = height * 1.0f / original;
            fm.descent = Math.round(fm.descent * ratio);
            fm.ascent = fm.descent - height;
        }
    }
}
