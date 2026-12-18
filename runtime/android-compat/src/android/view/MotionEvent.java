// SPDX-License-Identifier: GPL-3.0-or-later
// A touch. No touch input reaches the headless runtime; plugin code may make one (MotionEvent.obtain) to
// hand to a view, which does not handle it.
package android.view;

public final class MotionEvent {
    public static final int ACTION_DOWN = 0, ACTION_UP = 1, ACTION_MOVE = 2, ACTION_CANCEL = 3;

    private final long downTime, eventTime;
    private final int action, metaState;
    private final float x, y;

    private MotionEvent(long downTime, long eventTime, int action, float x, float y, int metaState) {
        this.downTime = downTime;
        this.eventTime = eventTime;
        this.action = action;
        this.x = x;
        this.y = y;
        this.metaState = metaState;
    }

    public static MotionEvent obtain(long downTime, long eventTime, int action, float x, float y, int metaState) {
        return new MotionEvent(downTime, eventTime, action, x, y, metaState);
    }

    public static MotionEvent obtain(MotionEvent other) {
        return new MotionEvent(other.downTime, other.eventTime, other.action, other.x, other.y, other.metaState);
    }

    public void recycle() {}

    public final int getAction() { return action; }
    public final int getActionMasked() { return action & 0xff; }
    public final float getX() { return x; }
    public final float getY() { return y; }
    public final float getRawX() { return x; }
    public final float getRawY() { return y; }
    public final long getDownTime() { return downTime; }
    public final long getEventTime() { return eventTime; }
    public final int getMetaState() { return metaState; }
}
