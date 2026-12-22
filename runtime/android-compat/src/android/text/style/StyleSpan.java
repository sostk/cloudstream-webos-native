// SPDX-License-Identifier: GPL-3.0-or-later
// Signatures follow the Android SDK (android.text.style).
package android.text.style;

import android.text.TextPaint;

public class StyleSpan extends MetricAffectingSpan {
    private final int style;

    public StyleSpan(int style) {
        this.style = style;
    }

    public int getStyle() { return style; }

    @Override
    public void updateDrawState(TextPaint ds) {
        updateMeasureState(ds);
    }

    /** As Android's: the paint's typeface with this style added. */
    @Override
    public void updateMeasureState(TextPaint paint) {
        android.graphics.Typeface old = paint.getTypeface();
        int oldStyle = old == null ? 0 : old.getStyle();
        paint.setTypeface(android.graphics.Typeface.create(old, oldStyle | style));
    }
}
