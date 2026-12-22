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

    /** Tracks key presses for long-press detection, as Android's; nothing here long-presses. */
    public static class DispatcherState {
        private final java.util.Map<Integer, Object> tracking = new java.util.HashMap<>();

        public void reset() { tracking.clear(); }
        public void reset(Object target) { tracking.values().removeIf(t -> t == target); }
        public void startTracking(KeyEvent event, Object target) { tracking.put(event.getKeyCode(), target); }
        public boolean isTracking(KeyEvent event) { return tracking.containsKey(event.getKeyCode()); }
        public void performedLongPress(KeyEvent event) {}
        public void handleUpEvent(KeyEvent event) { tracking.remove(event.getKeyCode()); }
    }

    public final boolean isTracking() { return false; }
    public final void startTracking() {}
    public final boolean isLongPress() { return false; }
    public final boolean isCanceled() { return false; }
    public final int getFlags() { return 0; }
    public final int getDeviceId() { return -1; }
    public final int getSource() { return 0x00000101; }
    public final int getScanCode() { return 0; }
    public final boolean hasNoModifiers() { return (metaState & (META_SHIFT_ON | META_ALT_ON | META_CTRL_ON)) == 0; }
    public final boolean hasModifiers(int modifiers) { return (metaState & (META_SHIFT_ON | META_ALT_ON | META_CTRL_ON)) == modifiers; }
    public final boolean isMetaPressed() { return false; }
    public final boolean isFunctionPressed() { return false; }
    public final boolean isNumLockOn() { return false; }
    public final boolean isCapsLockOn() { return false; }
    public final boolean isSystem() { return code == KEYCODE_BACK || code == KEYCODE_MENU; }
    public final int getModifiers() { return metaState & (META_SHIFT_ON | META_ALT_ON | META_CTRL_ON); }

    /** The character a key types: digits, letters and the space, as a US keyboard; 0 for any other key. */
    public int getUnicodeChar() { return getUnicodeChar(metaState); }

    public int getUnicodeChar(int metaState) {
        if (code >= KEYCODE_0 && code <= KEYCODE_9) return '0' + (code - KEYCODE_0);
        if (code >= KEYCODE_A && code <= KEYCODE_Z) return ((metaState & META_SHIFT_ON) != 0 ? 'A' : 'a') + (code - KEYCODE_A);
        if (code == KEYCODE_SPACE) return ' ';
        return 0;
    }

    public static final int KEYCODE_0 = 7, KEYCODE_9 = 16, KEYCODE_A = 29, KEYCODE_Z = 54;

    public final boolean dispatch(KeyEvent.Callback receiver, DispatcherState state, Object target) {
        switch (action) {
            case ACTION_DOWN: return receiver.onKeyDown(code, this);
            case ACTION_UP: return receiver.onKeyUp(code, this);
            default: return receiver.onKeyMultiple(code, repeat, this);
        }
    }

    public interface Callback {
        boolean onKeyDown(int keyCode, KeyEvent event);

        boolean onKeyLongPress(int keyCode, KeyEvent event);

        boolean onKeyUp(int keyCode, KeyEvent event);

        boolean onKeyMultiple(int keyCode, int count, KeyEvent event);
    }

    @Override
    public String toString() {
        return "KeyEvent { action=" + action + ", keyCode=" + code + ", repeatCount=" + repeat + " }";
    }
}
