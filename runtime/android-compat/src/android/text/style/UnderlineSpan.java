// SPDX-License-Identifier: GPL-3.0-or-later
// Signatures follow the Android SDK (android.text.style).
package android.text.style;

import android.text.TextPaint;

public class UnderlineSpan extends CharacterStyle implements UpdateAppearance {
    @Override
    public void updateDrawState(TextPaint ds) {
        ds.setUnderlineText(true);
    }
}
