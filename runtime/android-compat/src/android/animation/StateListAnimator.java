// SPDX-License-Identifier: GPL-3.0-or-later
// Type only: views keep it (setStateListAnimator) and nothing animates.
package android.animation;

public class StateListAnimator implements Cloneable {
    public StateListAnimator() {}

    @Override public StateListAnimator clone() {
        return new StateListAnimator();
    }
}
