// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.util.AttributeSet;

public class Switch extends CompoundButton {
    public Switch(Context context) {
        super(context);
    }

    public Switch(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public Switch(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    // Tints are kept, never drawn: the native app draws its own switch.
    private android.content.res.ColorStateList thumbTint, trackTint;

    public void setThumbTintList(android.content.res.ColorStateList tint) {
        thumbTint = tint;
    }

    public android.content.res.ColorStateList getThumbTintList() {
        return thumbTint;
    }

    public void setTrackTintList(android.content.res.ColorStateList tint) {
        trackTint = tint;
    }

    public android.content.res.ColorStateList getTrackTintList() {
        return trackTint;
    }
}
