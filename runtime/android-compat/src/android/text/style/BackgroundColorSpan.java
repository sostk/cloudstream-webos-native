// SPDX-License-Identifier: GPL-3.0-or-later
// Signatures follow the Android SDK (android.text.style).
package android.text.style;

import android.text.TextPaint;

public class BackgroundColorSpan extends CharacterStyle implements UpdateAppearance {
    private final int color;

    public BackgroundColorSpan(int color) {
        this.color = color;
    }

    public int getBackgroundColor() {
        return color;
    }

    @Override
    public void updateDrawState(TextPaint ds) {
        ds.bgColor = color;
    }
}
