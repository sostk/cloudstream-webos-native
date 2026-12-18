// SPDX-License-Identifier: GPL-3.0-or-later
// A key press. The TV's remote is the native app's: no key events reach plugin views, but plugin code may
// make and inspect one (a dialog's dispatchKeyEvent override).
package android.view;

public class KeyEvent {
    public static final int ACTION_DOWN = 0, ACTION_UP = 1, ACTION_MULTIPLE = 2;
    public static final int KEYCODE_UNKNOWN = 0, KEYCODE_BACK = 4, KEYCODE_DPAD_UP = 19, KEYCODE_DPAD_DOWN = 20,
            KEYCODE_DPAD_LEFT = 21, KEYCODE_DPAD_RIGHT = 22, KEYCODE_DPAD_CENTER = 23, KEYCODE_TAB = 61,
            KEYCODE_SPACE = 62, KEYCODE_ENTER = 66, KEYCODE_DEL = 67, KEYCODE_MENU = 82, KEYCODE_ESCAPE = 111,
            KEYCODE_MEDIA_PLAY_PAUSE = 85, KEYCODE_NUMPAD_ENTER = 160;
    public static final int META_SHIFT_ON = 0x1, META_ALT_ON = 0x2, META_CTRL_ON = 0x1000;

    private final long downTime, eventTime;
    private final int action, code, repeat, metaState;

    public KeyEvent(int action, int code) {
        this(0, 0, action, code, 0, 0);
    }

    public KeyEvent(long downTime, long eventTime, int action, int code, int repeat) {
        this(downTime, eventTime, action, code, repeat, 0);
    }

    public KeyEvent(long downTime, long eventTime, int action, int code, int repeat, int metaState) {
        this.downTime = downTime;
        this.eventTime = eventTime;
        this.action = action;
        this.code = code;
        this.repeat = repeat;
        this.metaState = metaState;
    }

    public final int getAction() { return action; }
    public final int getKeyCode() { return code; }
    public final int getRepeatCount() { return repeat; }
    public final int getMetaState() { return metaState; }
    public final long getDownTime() { return downTime; }
    public final long getEventTime() { return eventTime; }
    public final boolean isShiftPressed() { return (metaState & META_SHIFT_ON) != 0; }
    public final boolean isAltPressed() { return (metaState & META_ALT_ON) != 0; }
    public final boolean isCtrlPressed() { return (metaState & META_CTRL_ON) != 0; }

    @Override
    public String toString() {
        return "KeyEvent { action=" + action + ", keyCode=" + code + ", repeatCount=" + repeat + " }";
    }
}
