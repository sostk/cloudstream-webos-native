// SPDX-License-Identifier: GPL-3.0-or-later
// Signatures follow the Android SDK (android.text.style).
package android.text.style;

import android.text.TextPaint;

public class TypefaceSpan extends MetricAffectingSpan {
    private final String family;
    private final android.graphics.Typeface typeface;

    public TypefaceSpan(String family) {
        this.family = family;
        this.typeface = null;
    }

    public TypefaceSpan(android.graphics.Typeface typeface) {
        this.family = null;
        this.typeface = typeface;
    }

    public String getFamily() { return family; }
    public android.graphics.Typeface getTypeface() { return typeface; }

    @Override
    public void updateDrawState(TextPaint ds) {
        updateMeasureState(ds);
    }

    @Override
    public void updateMeasureState(TextPaint paint) {
        android.graphics.Typeface old = paint.getTypeface();
        int style = old == null ? 0 : old.getStyle();
        paint.setTypeface(typeface != null ? typeface : android.graphics.Typeface.create(family, style));
    }
}
