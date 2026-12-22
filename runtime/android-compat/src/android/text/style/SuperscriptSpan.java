// SPDX-License-Identifier: GPL-3.0-or-later
// Signatures follow the Android SDK (android.text.style).
package android.text.style;

import android.text.TextPaint;

public class SuperscriptSpan extends MetricAffectingSpan {
    @Override
    public void updateDrawState(TextPaint ds) {
        ds.baselineShift += (int) (ds.ascent() / 2);
    }

    @Override
    public void updateMeasureState(TextPaint ds) {
        ds.baselineShift += (int) (ds.ascent() / 2);
    }
}
