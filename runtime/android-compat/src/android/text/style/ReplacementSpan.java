// SPDX-License-Identifier: GPL-3.0-or-later
// Signatures follow the Android SDK (android.text.style).
package android.text.style;

import android.graphics.Paint;

/** A span drawn in place of its characters; its size comes from getSize. */
public abstract class ReplacementSpan extends MetricAffectingSpan {
    private CharSequence contentDescription;

    public abstract int getSize(Paint paint, CharSequence text, int start, int end, Paint.FontMetricsInt fm);

    public abstract void draw(android.graphics.Canvas canvas, CharSequence text, int start, int end, float x, int top, int y, int bottom, Paint paint);

    public CharSequence getContentDescription() {
        return contentDescription;
    }

    public void setContentDescription(CharSequence contentDescription) {
        this.contentDescription = contentDescription;
    }

    @Override
    public void updateMeasureState(android.text.TextPaint p) {}

    @Override
    public void updateDrawState(android.text.TextPaint ds) {}
}
