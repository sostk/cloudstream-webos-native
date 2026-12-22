// SPDX-License-Identifier: GPL-3.0-or-later
// Colours for view states (tints of switches and progress bars). Kept, never drawn: the native app
// styles dialogs itself. getColorForState matches as Android does: the first entry whose states all hold.
package android.content.res;

public class ColorStateList {
    private final int[][] states;
    private final int[] colors;

    public ColorStateList(int[][] states, int[] colors) {
        this.states = states;
        this.colors = colors;
    }

    public static ColorStateList valueOf(int color) {
        return new ColorStateList(new int[][] {new int[0]}, new int[] {color});
    }

    /** As Android's: the colour of the entry without states, else of the first entry. */
    public int getDefaultColor() {
        for (int i = 0; i < states.length && i < colors.length; i++) {
            if (states[i].length == 0) return colors[i];
        }
        return colors.length == 0 ? 0xFFFF0000 : colors[0];
    }

    public int getColorForState(int[] stateSet, int defaultColor) {
        for (int i = 0; i < states.length && i < colors.length; i++) {
            if (matches(states[i], stateSet)) return colors[i];
        }
        return defaultColor;
    }

    public boolean isStateful() {
        return states.length > 1 || (states.length == 1 && states[0].length > 0);
    }

    // A positive state must be in the set, a negative one (-state) must not.
    private static boolean matches(int[] spec, int[] stateSet) {
        for (int s : spec) {
            boolean found = false;
            if (stateSet != null) {
                for (int t : stateSet) {
                    if (t == Math.abs(s)) found = true;
                }
            }
            if (found != (s > 0)) return false;
        }
        return true;
    }
}
