// SPDX-License-Identifier: GPL-3.0-or-later
// Signatures follow the Android SDK (android.text.style).
package android.text.style;

import android.text.TextPaint;

public class RelativeSizeSpan extends MetricAffectingSpan {
    private final float proportion;

    public RelativeSizeSpan(float proportion) {
        this.proportion = proportion;
    }

    public float getSizeChange() { return proportion; }

    @Override
    public void updateDrawState(TextPaint ds) {
        updateMeasureState(ds);
    }

    @Override
    public void updateMeasureState(TextPaint ds) {
        ds.setTextSize(ds.getTextSize() * proportion);
    }
}
