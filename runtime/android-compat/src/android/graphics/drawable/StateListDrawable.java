// SPDX-License-Identifier: GPL-3.0-or-later
// A drawable per view state (focused, pressed). Kept and never drawn, like every Drawable here.
package android.graphics.drawable;

import java.util.ArrayList;
import java.util.List;

public class StateListDrawable extends Drawable {
    private final List<int[]> states = new ArrayList<>();
    private final List<Drawable> drawables = new ArrayList<>();

    public StateListDrawable() {}

    public void addState(int[] stateSet, Drawable drawable) {
        states.add(stateSet);
        drawables.add(drawable);
    }

    public int getStateCount() {
        return states.size();
    }

    public Drawable getStateDrawable(int index) {
        return drawables.get(index);
    }

    public int[] getStateSet(int index) {
        return states.get(index);
    }
}
