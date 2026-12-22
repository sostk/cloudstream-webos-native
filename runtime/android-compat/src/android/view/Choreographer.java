// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

/**
 * Android's frame clock, on a looper's thread. There is no display: frames run at a fixed 60 Hz, only
 * while something asked for one, in Android's order: input, animation (frame callbacks), insets
 * animation, traversal (the view root's measure and layout), commit. Frame times are System.nanoTime.
 */
public final class Choreographer {
    public interface FrameCallback {
        void doFrame(long frameTimeNanos);
    }

    public interface VsyncCallback {
        void onVsync(FrameData data);
    }

    public static class FrameData {
        private final long frameTimeNanos;

        FrameData(long frameTimeNanos) {
            this.frameTimeNanos = frameTimeNanos;
        }

        public long getFrameTimeNanos() {
            return frameTimeNanos;
        }
    }

    public static final int CALLBACK_INPUT = 0, CALLBACK_ANIMATION = 1, CALLBACK_INSETS_ANIMATION = 2,
            CALLBACK_TRAVERSAL = 3, CALLBACK_COMMIT = 4;
    private static final int TYPES = 5;
    static final long FRAME_NANOS = 16_666_667L;

    private static final ThreadLocal<Choreographer> INSTANCE = ThreadLocal.withInitial(() -> {
        Looper looper = Looper.myLooper();
        if (looper == null) throw new IllegalStateException("The current thread must have a looper!");
        return new Choreographer(looper);
    });

    private static final class Entry {
        final Object action, token;
        final long dueNanos;

        Entry(Object action, Object token, long dueNanos) {
            this.action = action;
            this.token = token;
            this.dueNanos = dueNanos;
        }
    }

    private final Handler handler;
    @SuppressWarnings({"unchecked", "rawtypes"})
    private final java.util.List<Entry>[] queues = new java.util.List[TYPES];
    private boolean scheduled;
    private long lastFrameNanos;
    private final Runnable frame = this::doFrame;

    private Choreographer(Looper looper) {
        handler = new Handler(looper);
        for (int i = 0; i < TYPES; i++) queues[i] = new java.util.ArrayList<>();
    }

    public static Choreographer getInstance() {
        return INSTANCE.get();
    }

    public static Choreographer getMainThreadInstance() {
        return getInstance();
    }

    public static long getFrameDelay() {
        return 10;
    }

    public long getFrameTimeNanos() {
        return lastFrameNanos;
    }

    public long getFrameTime() {
        return lastFrameNanos / 1_000_000;
    }

    public void postFrameCallback(FrameCallback callback) {
        postFrameCallbackDelayed(callback, 0);
    }

    public void postFrameCallbackDelayed(FrameCallback callback, long delayMillis) {
        if (callback == null) throw new IllegalArgumentException("callback must not be null");
        post(CALLBACK_ANIMATION, callback, null, delayMillis);
    }

    public void removeFrameCallback(FrameCallback callback) {
        if (callback == null) throw new IllegalArgumentException("callback must not be null");
        remove(CALLBACK_ANIMATION, callback, null);
    }

    public void postVsyncCallback(VsyncCallback callback) {
        post(CALLBACK_ANIMATION, callback, null, 0);
    }

    public void removeVsyncCallback(VsyncCallback callback) {
        remove(CALLBACK_ANIMATION, callback, null);
    }

    /** Hidden on Android; the view root and animation helpers use it. */
    public void postCallback(int callbackType, Runnable action, Object token) {
        postCallbackDelayed(callbackType, action, token, 0);
    }

    public void postCallbackDelayed(int callbackType, Runnable action, Object token, long delayMillis) {
        if (action == null) throw new IllegalArgumentException("action must not be null");
        post(callbackType, action, token, delayMillis);
    }

    public void removeCallbacks(int callbackType, Runnable action, Object token) {
        remove(callbackType, action, token);
    }

    private void post(int type, Object action, Object token, long delayMillis) {
        if (type < 0 || type >= TYPES) throw new IllegalArgumentException("callbackType is invalid");
        long due = System.nanoTime() + Math.max(0, delayMillis) * 1_000_000L;
        synchronized (queues) {
            queues[type].add(new Entry(action, token, due));
        }
        schedule(delayMillis);
    }

    private void remove(int type, Object action, Object token) {
        synchronized (queues) {
            queues[type].removeIf(e -> (action == null || e.action == action) && (token == null || e.token == token));
        }
    }

    private void schedule(long delayMillis) {
        synchronized (queues) {
            if (scheduled && delayMillis > 0) return;
            if (scheduled) handler.removeCallbacks(frame);
            scheduled = true;
        }
        // The next 60 Hz tick after the delay.
        long now = System.nanoTime();
        long next = lastFrameNanos + FRAME_NANOS;
        long wait = Math.max(Math.max(0, next - now), Math.max(0, delayMillis) * 1_000_000L);
        handler.postAtTime(frame, SystemClock.uptimeMillis() + wait / 1_000_000L);
    }

    private void doFrame() {
        long frameTime = System.nanoTime();
        synchronized (queues) {
            scheduled = false;
        }
        lastFrameNanos = frameTime;
        for (int type = 0; type < TYPES; type++) {
            java.util.List<Entry> due = new java.util.ArrayList<>();
            synchronized (queues) {
                java.util.Iterator<Entry> it = queues[type].iterator();
                while (it.hasNext()) {
                    Entry e = it.next();
                    if (e.dueNanos <= frameTime) {
                        due.add(e);
                        it.remove();
                    }
                }
            }
            for (Entry e : due) {
                if (e.action instanceof FrameCallback) ((FrameCallback) e.action).doFrame(frameTime);
                else if (e.action instanceof VsyncCallback) ((VsyncCallback) e.action).onVsync(new FrameData(frameTime));
                else ((Runnable) e.action).run();
            }
        }
        boolean more = false;
        long soonest = Long.MAX_VALUE;
        synchronized (queues) {
            for (java.util.List<Entry> q : queues) {
                for (Entry e : q) {
                    more = true;
                    soonest = Math.min(soonest, e.dueNanos);
                }
            }
        }
        if (more) schedule(Math.max(0, (soonest - System.nanoTime()) / 1_000_000L));
    }
}
