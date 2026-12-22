// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

/**
 * The root of a window's view tree, as Android's ViewRootImpl: the decor view's parent. The first
 * traversal attaches the tree and gives it window focus; each traversal measures and lays it out to the
 * window's size when a layout was asked for, then runs the global-layout and pre-draw listeners.
 * Traversals run in the traversal step of a Choreographer frame on the main looper. Nothing is drawn:
 * the native app renders what the dialog protocol describes.
 */
public final class ViewRootImpl implements ViewParent {
    private final View host;
    private final int windowWidth, windowHeight, widthDimension, heightDimension;
    private final View.AttachInfo attachInfo;
    private final Choreographer choreographer;
    private boolean traversalScheduled, layoutRequested = true, first = true, inLayout, dead;
    private final Runnable traversal = this::doTraversal;

    /**
     * A window of `windowWidth` by `windowHeight` px holding `host`, which is sized by
     * `widthDimension` and `heightDimension` (MATCH_PARENT, WRAP_CONTENT or px), as a window's layout
     * params size it. Call on the main looper.
     */
    public ViewRootImpl(View host, int windowWidth, int windowHeight, int widthDimension, int heightDimension) {
        if (host.getParent() != null) throw new IllegalStateException("The view already has a parent: " + host);
        this.host = host;
        this.windowWidth = windowWidth;
        this.windowHeight = windowHeight;
        this.widthDimension = widthDimension;
        this.heightDimension = heightDimension;
        android.os.Looper looper = android.os.Looper.myLooper();
        if (looper == null) throw new IllegalStateException("A view root needs a looper");
        attachInfo = new View.AttachInfo(this, new android.os.Handler(looper));
        attachInfo.rootView = host;
        choreographer = Choreographer.getInstance();
        host.assignParent(this);
        scheduleTraversals();
    }

    public View getView() {
        return host;
    }

    Choreographer choreographer() {
        return choreographer;
    }

    boolean isInLayout() {
        return inLayout;
    }

    void scheduleTraversals() {
        if (traversalScheduled || dead) return;
        traversalScheduled = true;
        choreographer.postCallback(Choreographer.CALLBACK_TRAVERSAL, traversal, null);
    }

    /** Runs any traversal that is due now, as a frame would (the runtime uses it before describing the tree). */
    public void doTraversalNow() {
        if (traversalScheduled) {
            choreographer.removeCallbacks(Choreographer.CALLBACK_TRAVERSAL, traversal, null);
            doTraversal();
        }
    }

    private void doTraversal() {
        traversalScheduled = false;
        if (dead) return;
        attachInfo.drawingTime = android.os.SystemClock.uptimeMillis();
        if (first) {
            first = false;
            host.dispatchAttachedToWindow(attachInfo, View.VISIBLE);
            attachInfo.treeObserver.dispatchOnWindowAttachedChange(true);
            host.dispatchApplyWindowInsets(WindowInsets.CONSUMED);
            attachInfo.hasWindowFocus = true;
            host.dispatchWindowFocusChanged(true);
            attachInfo.treeObserver.dispatchOnWindowFocusChange(true);
        }
        if (layoutRequested || host.isLayoutRequested()) {
            layoutRequested = false;
            host.measure(rootMeasureSpec(windowWidth, widthDimension), rootMeasureSpec(windowHeight, heightDimension));
            inLayout = true;
            try {
                host.layout(0, 0, host.getMeasuredWidth(), host.getMeasuredHeight());
            } finally {
                inLayout = false;
            }
            attachInfo.treeObserver.dispatchOnGlobalLayout();
        }
        attachInfo.treeObserver.dispatchOnPreDraw();
    }

    private static int rootMeasureSpec(int windowSize, int rootDimension) {
        if (rootDimension == ViewGroup.LayoutParams.MATCH_PARENT) return View.MeasureSpec.makeMeasureSpec(windowSize, View.MeasureSpec.EXACTLY);
        if (rootDimension == ViewGroup.LayoutParams.WRAP_CONTENT) return View.MeasureSpec.makeMeasureSpec(windowSize, View.MeasureSpec.AT_MOST);
        return View.MeasureSpec.makeMeasureSpec(rootDimension, View.MeasureSpec.EXACTLY);
    }

    /** Detaches the tree (the window is gone). */
    public void die() {
        if (dead) return;
        dead = true;
        choreographer.removeCallbacks(Choreographer.CALLBACK_TRAVERSAL, traversal, null);
        if (!first) {
            attachInfo.treeObserver.dispatchOnWindowAttachedChange(false);
            host.dispatchDetachedFromWindow();
        }
        host.assignParent(null);
    }

    /** Gives a key to the tree, as the window's input stage does; true when a view handled it. */
    public boolean dispatchKey(KeyEvent event) {
        return !dead && host.dispatchKeyEvent(event);
    }

    // ---- ViewParent ------------------------------------------------------------------------------

    @Override public ViewParent getParent() { return null; }
    @Override public void requestChildFocus(View child, View focused) {}
    @Override public void clearChildFocus(View child) {}

    @Override
    public void requestLayout() {
        layoutRequested = true;
        scheduleTraversals();
    }

    @Override
    public boolean isLayoutRequested() {
        return layoutRequested;
    }

    /** No focus finder: moving focus between views by direction is the native app's. */
    @Override
    public View focusSearch(View v, int direction) {
        return null;
    }

    @Override
    public void invalidateChild(View child, android.graphics.Rect r) {
        scheduleTraversals();
    }

    @Override
    public void onDescendantInvalidated(View child, View target) {
        scheduleTraversals();
    }

    @Override
    public void requestDisallowInterceptTouchEvent(boolean disallowIntercept) {}
}
