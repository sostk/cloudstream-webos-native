// SPDX-License-Identifier: GPL-3.0-or-later
// Signatures follow the Android SDK (android.text.style).
package android.text.style;

import android.text.TextPaint;

public class ScaleXSpan extends MetricAffectingSpan {
    private final float proportion;

    public ScaleXSpan(float proportion) {
        this.proportion = proportion;
    }

    public float getScaleX() { return proportion; }

    @Override
    public void updateDrawState(TextPaint ds) {
        updateMeasureState(ds);
    }

    @Override
    public void updateMeasureState(TextPaint ds) {
        ds.setTextScaleX(ds.getTextScaleX() * proportion);
    }
}
