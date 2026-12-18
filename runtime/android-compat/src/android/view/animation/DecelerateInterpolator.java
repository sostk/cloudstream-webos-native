// SPDX-License-Identifier: GPL-3.0-or-later
// Android's curve; nothing animates in the headless runtime (ViewPropertyAnimator ends at once), but a
// plugin may ask it for values.
package android.view.animation;

public class DecelerateInterpolator implements Interpolator {
    private final float factor;

    public DecelerateInterpolator() {
        this(1.0f);
    }

    public DecelerateInterpolator(float factor) {
        this.factor = factor;
    }

    @Override
    public float getInterpolation(float input) {
        if (factor == 1.0f) return 1.0f - (1.0f - input) * (1.0f - input);
        return (float) (1.0f - Math.pow(1.0f - input, 2 * factor));
    }
}
