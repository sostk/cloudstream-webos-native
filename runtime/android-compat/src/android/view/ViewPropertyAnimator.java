// SPDX-License-Identifier: GPL-3.0-or-later
// View.animate(). Nothing is drawn in the headless runtime, so an animation ends as soon as it starts:
// the end values are set, then the end action runs on the main thread, as Android runs it when the
// animation ends. As there, it starts by itself on the main thread if start() is never called.
package android.view;

import android.os.Handler;
import android.os.Looper;

public class ViewPropertyAnimator {
    private final View view;
    private Float alpha, scaleX, scaleY, translationX, translationY;
    private long duration = 300, startDelay;
    private android.animation.TimeInterpolator interpolator;
    private Runnable startAction, endAction;
    private boolean scheduled;

    ViewPropertyAnimator(View view) {
        this.view = view;
    }

    private ViewPropertyAnimator changed() {
        if (!scheduled) {
            scheduled = true;
            new Handler(Looper.getMainLooper()).post(this::start);
        }
        return this;
    }

    public ViewPropertyAnimator alpha(float value) { alpha = value; return changed(); }
    public ViewPropertyAnimator alphaBy(float value) { alpha = view.getAlpha() + value; return changed(); }
    public ViewPropertyAnimator scaleX(float value) { scaleX = value; return changed(); }
    public ViewPropertyAnimator scaleY(float value) { scaleY = value; return changed(); }
    public ViewPropertyAnimator translationX(float value) { translationX = value; return changed(); }
    public ViewPropertyAnimator translationY(float value) { translationY = value; return changed(); }

    public ViewPropertyAnimator setDuration(long duration) {
        if (duration < 0) throw new IllegalArgumentException("Animators cannot have negative duration: " + duration);
        this.duration = duration;
        return this;
    }

    public long getDuration() { return duration; }

    public ViewPropertyAnimator setStartDelay(long delay) {
        if (delay < 0) throw new IllegalArgumentException("Animators cannot have negative start delay: " + delay);
        startDelay = delay;
        return this;
    }

    public long getStartDelay() { return startDelay; }

    public ViewPropertyAnimator setInterpolator(android.animation.TimeInterpolator interpolator) {
        this.interpolator = interpolator;
        return this;
    }

    public android.animation.TimeInterpolator getInterpolator() { return interpolator; }

    public ViewPropertyAnimator withStartAction(Runnable action) { startAction = action; return changed(); }
    public ViewPropertyAnimator withEndAction(Runnable action) { endAction = action; return changed(); }

    public void start() {
        if (alpha == null && scaleX == null && scaleY == null && translationX == null && translationY == null
                && startAction == null && endAction == null) {
            return;  // already run, or nothing to do
        }
        Runnable start = startAction, end = endAction;
        startAction = endAction = null;
        if (start != null) start.run();
        if (alpha != null) view.setAlpha(alpha);
        if (scaleX != null) view.setScaleX(scaleX);
        if (scaleY != null) view.setScaleY(scaleY);
        if (translationX != null) view.setTranslationX(translationX);
        if (translationY != null) view.setTranslationY(translationY);
        alpha = scaleX = scaleY = translationX = translationY = null;
        scheduled = false;
        if (end != null) new Handler(Looper.getMainLooper()).post(end);
    }

    /** The values stay where they are and the end action does not run, as on Android. */
    public void cancel() {
        alpha = scaleX = scaleY = translationX = translationY = null;
        startAction = endAction = null;
    }
}
