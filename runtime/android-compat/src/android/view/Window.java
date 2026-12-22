// SPDX-License-Identifier: GPL-3.0-or-later
// A dialog's or activity's window (Dialog.getWindow, Activity.getWindow). There is no window: the native
// app shows the dialog as its own card, so flags, size, background and keyboard mode are kept and change
// nothing. Its decor view holds the content, as Android's, so code that finds the content through it, or
// keeps view-tree owners on it (AndroidX's ComponentDialog and DialogFragment), works.
package android.view;

import android.content.Context;
import android.graphics.drawable.Drawable;

public class Window {
    /** android.R.id.content: the frame in the decor view that holds what setContentView sets. */
    public static final int ID_ANDROID_CONTENT = 0x01020002;
    public static final int FEATURE_NO_TITLE = 1;

    private final Context context;
    private android.widget.FrameLayout decor, content;

    public Window(Context context) {
        this.context = context;
    }

    public final Context getContext() {
        return context;
    }

    public View getDecorView() {
        if (decor == null) {
            decor = new android.widget.FrameLayout(context);
            content = new android.widget.FrameLayout(context);
            content.setId(ID_ANDROID_CONTENT);
            decor.addView(content);
        }
        return decor;
    }

    public View peekDecorView() {
        return decor;
    }

    public <T extends View> T findViewById(int id) {
        return getDecorView().findViewById(id);
    }

    public void setContentView(View view) {
        getDecorView();
        content.removeAllViews();
        if (view != null) content.addView(view, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    public void addContentView(View view, ViewGroup.LayoutParams params) {
        getDecorView();
        content.addView(view, params);
    }

    public boolean requestFeature(int featureId) {
        return true;
    }
    private int flags, softInputMode, width = -2, height = -2, gravity;
    private Drawable background;
    private boolean decorFitsSystemWindows = true;
    private float dimAmount = 0.6f;

    public void addFlags(int flags) { this.flags |= flags; }
    public void clearFlags(int flags) { this.flags &= ~flags; }
    public void setFlags(int flags, int mask) { this.flags = (this.flags & ~mask) | (flags & mask); }
    public int getFlags() { return flags; }

    public int layoutWidth() {
        return width;
    }

    public int layoutHeight() {
        return height;
    }

    public interface Callback {
        boolean dispatchKeyEvent(KeyEvent event);
        boolean dispatchKeyShortcutEvent(KeyEvent event);
        boolean dispatchTouchEvent(MotionEvent event);
        boolean dispatchTrackballEvent(MotionEvent event);
        boolean dispatchGenericMotionEvent(MotionEvent event);
        boolean dispatchPopulateAccessibilityEvent(android.view.accessibility.AccessibilityEvent event);
        View onCreatePanelView(int featureId);
        boolean onCreatePanelMenu(int featureId, Menu menu);
        boolean onPreparePanel(int featureId, View view, Menu menu);
        boolean onMenuOpened(int featureId, Menu menu);
        boolean onMenuItemSelected(int featureId, MenuItem item);
        void onWindowAttributesChanged(WindowManager.LayoutParams attrs);
        void onContentChanged();
        void onWindowFocusChanged(boolean hasFocus);
        void onAttachedToWindow();
        void onDetachedFromWindow();
        void onPanelClosed(int featureId, Menu menu);
        boolean onSearchRequested();
        ActionMode onWindowStartingActionMode(ActionMode.Callback callback);
        void onActionModeStarted(ActionMode mode);
        void onActionModeFinished(ActionMode mode);
    }

    public interface OnFrameMetricsAvailableListener {
        void onFrameMetricsAvailable(Window window, Object frameMetrics, int dropCountSinceLastInvocation);
    }

    private Callback callback;

    public void setCallback(Callback callback) { this.callback = callback; }
    public final Callback getCallback() { return callback; }

    public void setLayout(int width, int height) {
        this.width = width;
        this.height = height;
    }

    public void setBackgroundDrawable(Drawable drawable) { background = drawable; }
    public void setBackgroundDrawableResource(int resId) {}
    public void setSoftInputMode(int mode) { softInputMode = mode; }
    public void setDecorFitsSystemWindows(boolean fits) { decorFitsSystemWindows = fits; }
    public void setGravity(int gravity) { this.gravity = gravity; }
    public void setDimAmount(float amount) { dimAmount = amount; }
    public void setWindowAnimations(int resId) {}
    public void setStatusBarColor(int color) {}
    public void setNavigationBarColor(int color) {}
}
