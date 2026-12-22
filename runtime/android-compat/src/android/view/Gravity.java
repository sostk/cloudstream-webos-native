// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.graphics.Rect;

/** Android's Gravity: the constants and the placement arithmetic. */
public class Gravity {
    public static final int NO_GRAVITY = 0, AXIS_SPECIFIED = 0x0001, AXIS_PULL_BEFORE = 0x0002,
            AXIS_PULL_AFTER = 0x0004, AXIS_CLIP = 0x0008, AXIS_X_SHIFT = 0, AXIS_Y_SHIFT = 4;
    public static final int TOP = (AXIS_PULL_BEFORE | AXIS_SPECIFIED) << AXIS_Y_SHIFT,
            BOTTOM = (AXIS_PULL_AFTER | AXIS_SPECIFIED) << AXIS_Y_SHIFT,
            LEFT = (AXIS_PULL_BEFORE | AXIS_SPECIFIED) << AXIS_X_SHIFT,
            RIGHT = (AXIS_PULL_AFTER | AXIS_SPECIFIED) << AXIS_X_SHIFT,
            CENTER_VERTICAL = AXIS_SPECIFIED << AXIS_Y_SHIFT, FILL_VERTICAL = TOP | BOTTOM,
            CENTER_HORIZONTAL = AXIS_SPECIFIED << AXIS_X_SHIFT, FILL_HORIZONTAL = LEFT | RIGHT,
            CENTER = CENTER_VERTICAL | CENTER_HORIZONTAL, FILL = FILL_VERTICAL | FILL_HORIZONTAL,
            CLIP_VERTICAL = AXIS_CLIP << AXIS_Y_SHIFT, CLIP_HORIZONTAL = AXIS_CLIP << AXIS_X_SHIFT,
            RELATIVE_LAYOUT_DIRECTION = 0x00800000,
            HORIZONTAL_GRAVITY_MASK = (AXIS_SPECIFIED | AXIS_PULL_BEFORE | AXIS_PULL_AFTER) << AXIS_X_SHIFT,
            VERTICAL_GRAVITY_MASK = (AXIS_SPECIFIED | AXIS_PULL_BEFORE | AXIS_PULL_AFTER) << AXIS_Y_SHIFT,
            DISPLAY_CLIP_VERTICAL = 0x10000000, DISPLAY_CLIP_HORIZONTAL = 0x01000000,
            START = RELATIVE_LAYOUT_DIRECTION | LEFT, END = RELATIVE_LAYOUT_DIRECTION | RIGHT,
            RELATIVE_HORIZONTAL_GRAVITY_MASK = START | END;

    public static int getAbsoluteGravity(int gravity, int layoutDirection) {
        int result = gravity;
        if ((result & RELATIVE_LAYOUT_DIRECTION) > 0) {
            boolean rtl = layoutDirection == View.LAYOUT_DIRECTION_RTL;
            if ((result & START) == START) {
                result &= ~START;
                result |= rtl ? RIGHT : LEFT;
            } else if ((result & END) == END) {
                result &= ~END;
                result |= rtl ? LEFT : RIGHT;
            }
            result &= ~RELATIVE_LAYOUT_DIRECTION;
        }
        return result;
    }

    public static void apply(int gravity, int w, int h, Rect container, Rect outRect) {
        apply(gravity, w, h, container, 0, 0, outRect);
    }

    public static void apply(int gravity, int w, int h, Rect container, Rect outRect, int layoutDirection) {
        apply(getAbsoluteGravity(gravity, layoutDirection), w, h, container, 0, 0, outRect);
    }

    public static void apply(int gravity, int w, int h, Rect container, int xAdj, int yAdj, Rect outRect, int layoutDirection) {
        apply(getAbsoluteGravity(gravity, layoutDirection), w, h, container, xAdj, yAdj, outRect);
    }

    public static void apply(int gravity, int w, int h, Rect container, int xAdj, int yAdj, Rect outRect) {
        switch (gravity & ((AXIS_PULL_BEFORE | AXIS_PULL_AFTER) << AXIS_X_SHIFT)) {
            case 0:
                outRect.left = container.left + ((container.right - container.left - w) / 2) + xAdj;
                outRect.right = outRect.left + w;
                if ((gravity & (AXIS_CLIP << AXIS_X_SHIFT)) == (AXIS_CLIP << AXIS_X_SHIFT)) {
                    outRect.left = Math.max(outRect.left, container.left);
                    outRect.right = Math.min(outRect.right, container.right);
                }
                break;
            case AXIS_PULL_BEFORE << AXIS_X_SHIFT:
                outRect.left = container.left + xAdj;
                outRect.right = outRect.left + w;
                break;
            case AXIS_PULL_AFTER << AXIS_X_SHIFT:
                outRect.right = container.right - xAdj;
                outRect.left = outRect.right - w;
                break;
            default:
                outRect.left = container.left + xAdj;
                outRect.right = container.right + xAdj;
        }
        switch (gravity & ((AXIS_PULL_BEFORE | AXIS_PULL_AFTER) << AXIS_Y_SHIFT)) {
            case 0:
                outRect.top = container.top + ((container.bottom - container.top - h) / 2) + yAdj;
                outRect.bottom = outRect.top + h;
                if ((gravity & (AXIS_CLIP << AXIS_Y_SHIFT)) == (AXIS_CLIP << AXIS_Y_SHIFT)) {
                    outRect.top = Math.max(outRect.top, container.top);
                    outRect.bottom = Math.min(outRect.bottom, container.bottom);
                }
                break;
            case AXIS_PULL_BEFORE << AXIS_Y_SHIFT:
                outRect.top = container.top + yAdj;
                outRect.bottom = outRect.top + h;
                break;
            case AXIS_PULL_AFTER << AXIS_Y_SHIFT:
                outRect.bottom = container.bottom - yAdj;
                outRect.top = outRect.bottom - h;
                break;
            default:
                outRect.top = container.top + yAdj;
                outRect.bottom = container.bottom + yAdj;
        }
    }

    public static void applyDisplay(int gravity, Rect display, Rect inoutObj, int layoutDirection) {}
}
