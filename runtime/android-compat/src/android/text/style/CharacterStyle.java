// SPDX-License-Identifier: GPL-3.0-or-later
// Signatures follow the Android SDK (android.text.style).
package android.text.style;

import android.text.TextPaint;

/** A span that changes how characters look; it applies itself to the paint that draws (or measures) them. */
public abstract class CharacterStyle {
    public abstract void updateDrawState(TextPaint tp);

    public static CharacterStyle wrap(CharacterStyle cs) {
        return cs;
    }

    public CharacterStyle getUnderlying() {
        return this;
    }
}
