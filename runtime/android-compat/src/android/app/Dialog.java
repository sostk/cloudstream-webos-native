// SPDX-License-Identifier: GPL-3.0-or-later
// A dialog the native app renders: show() hands it to the UI host (org.csweb.compat.ui.UiHost), which
// describes it to the app and applies the user's answer. There is no window or drawing.
package android.app;

import android.content.Context;
import android.content.DialogInterface;
import android.view.View;

import org.csweb.compat.ui.UiHost;

public class Dialog implements DialogInterface, android.view.Window.Callback, android.view.KeyEvent.Callback {
    private final Context context;
    CharSequence title;
    View content;
    boolean cancelable = true;
    private boolean showing;
    private OnCancelListener onCancel;
    private OnDismissListener onDismiss;
    private OnShowListener onShow;

    public Dialog(Context context) {
        this(context, 0);
    }

    public Dialog(Context context, int themeResId) {
        if (context == null) throw new NullPointerException("context");
        this.context = context;
    }

    public final Context getContext() {
        return context;
    }

    public void setTitle(CharSequence title) {
        this.title = title;
    }

    public void setTitle(int titleId) {
        setTitle(context.getText(titleId));
    }

    /** The title last set; used by the UI host. */
    public CharSequence getTitleText() {
        return title;
    }

    public void setContentView(View view) {
        content = view;
        getWindow().setContentView(view);
    }

    public void setContentView(View view, android.view.ViewGroup.LayoutParams params) {
        if (view != null && params != null) view.setLayoutParams(params);
        setContentView(view);
    }

    /** As Android's: added beside the content. The UI host describes the content view only. */
    public void addContentView(View view, android.view.ViewGroup.LayoutParams params) {
        getWindow().addContentView(view, params);
        if (content == null) content = view;
    }

    public boolean requestWindowFeature(int featureId) {
        return getWindow().requestFeature(featureId);
    }

    private Activity owner;

    public final void setOwnerActivity(Activity activity) {
        owner = activity;
    }

    public final Activity getOwnerActivity() {
        return owner;
    }

    /** Called once, at the first show() or create(), as on Android (AndroidX's ComponentDialog starts its lifecycle here). */
    protected void onCreate(android.os.Bundle savedInstanceState) {}

    /** Called by show(), before the dialog is handed to the UI host. */
    protected void onStart() {}

    /** Called by dismiss(), after the UI host is told. */
    protected void onStop() {}

    public android.os.Bundle onSaveInstanceState() {
        return new android.os.Bundle();
    }

    public void onRestoreInstanceState(android.os.Bundle savedInstanceState) {}

    public void setContentView(int layoutResID) {
        setContentView(android.view.LayoutInflater.from(context).inflate(layoutResID, null));
    }

    /**
     * The content view; used by the UI host. A dialog whose content was put in through its window
     * (AppCompatDialog's delegate does) has the window's content: its one child, else the frame.
     */
    public View getContentView() {
        if (content != null || window == null) return content;
        android.view.ViewGroup frame = window.findViewById(android.view.Window.ID_ANDROID_CONTENT);
        if (frame == null || frame.getChildCount() == 0) return null;
        return frame.getChildCount() == 1 ? frame.getChildAt(0) : frame;
    }

    /** As Android's: looked up in the window (the content, or what the window holds around it). */
    public <T extends View> T findViewById(int id) {
        if (window != null) return window.<T>findViewById(id);
        return content == null ? null : content.<T>findViewById(id);
    }

    public void setCancelable(boolean flag) {
        cancelable = flag;
    }

    public boolean isCancelable() {
        return cancelable;
    }

    public void setCanceledOnTouchOutside(boolean cancel) {}

    public void setOnCancelListener(OnCancelListener listener) {
        onCancel = listener;
    }

    public void setOnDismissListener(OnDismissListener listener) {
        onDismiss = listener;
    }

    public void setOnShowListener(OnShowListener listener) {
        onShow = listener;
    }

    private boolean created;

    /** AlertDialog builds its content here, before the first show(), as Dialog.onCreate does on Android. */
    void build() {}

    public void create() {
        if (!created) {
            created = true;
            build();
            onCreate(null);
        }
    }

    private android.view.ViewRootImpl root;

    /**
     * The view root holding the window's decor while the dialog shows, as WindowManager.addView makes on
     * Android: the content is attached, measured and laid out (views such as Compose's build their
     * content there). Null when hidden. Used by the UI host.
     */
    public android.view.ViewRootImpl getViewRoot() {
        return root;
    }

    public void show() {
        if (showing) return;
        create();
        onStart();
        UiHost host = UiHost.get("Dialog.show");
        android.util.DisplayMetrics m = new android.util.DisplayMetrics();
        m.setToDefaults();
        android.view.Window w = getWindow();
        // A view root needs a looper to run its traversals: plugin UI runs on the main looper. A dialog
        // shown on a thread without one (the runtime's own tests) is described without being attached.
        if (android.os.Looper.myLooper() != null) {
            root = new android.view.ViewRootImpl(w.getDecorView(), m.widthPixels, m.heightPixels, w.layoutWidth(), w.layoutHeight());
        }
        showing = true;
        host.shown(this);
        if (onShow != null) onShow.onShow(this);
    }

    public boolean isShowing() {
        return showing;
    }

    @Override
    public void dismiss() {
        if (!showing) return;
        showing = false;
        UiHost.get("Dialog.dismiss").dismissed(this);
        if (root != null) {
            root.die();
            root = null;
        }
        onStop();
        if (onDismiss != null) onDismiss.onDismiss(this);
    }

    @Override
    public void cancel() {
        if (onCancel != null && showing) onCancel.onCancel(this);
        dismiss();
    }

    public void hide() {
        dismiss();
    }

    private android.view.Window window;
    private OnKeyListener onKey;

    /** A window that keeps what is set on it; the native app shows the dialog as its own card. */
    public android.view.Window getWindow() {
        if (window == null) {
            window = new android.view.Window(context);
            window.setCallback(this);
        }
        return window;
    }

    public void setOnKeyListener(OnKeyListener listener) {
        onKey = listener;
    }

    /**
     * As Android's: the key listener, then onKeyDown / onKeyUp, where Back cancels a cancelable dialog.
     * The remote is the native app's, so only plugin code calls this (an override calling super).
     */
    public boolean dispatchKeyEvent(android.view.KeyEvent event) {
        if (onKey != null && onKey.onKey(this, event.getKeyCode(), event)) return true;
        if (root != null && root.dispatchKey(event)) return true;
        return event.getAction() == android.view.KeyEvent.ACTION_DOWN ? onKeyDown(event.getKeyCode(), event)
                : event.getAction() == android.view.KeyEvent.ACTION_UP && onKeyUp(event.getKeyCode(), event);
    }

    public boolean onKeyDown(int keyCode, android.view.KeyEvent event) {
        return keyCode == android.view.KeyEvent.KEYCODE_BACK || keyCode == android.view.KeyEvent.KEYCODE_ESCAPE;
    }

    public boolean onKeyUp(int keyCode, android.view.KeyEvent event) {
        if (keyCode == android.view.KeyEvent.KEYCODE_BACK || keyCode == android.view.KeyEvent.KEYCODE_ESCAPE) {
            onBackPressed();
            return true;
        }
        return false;
    }

    public void onBackPressed() {
        if (cancelable) cancel();
    }

    // ---- Window.Callback: what a window tells its owner. Nothing reaches these but the runtime's own
    // calls (no touch, menus, panels or search on the TV plane); they do what Android's base class does.
    public boolean dispatchKeyShortcutEvent(android.view.KeyEvent event) { return false; }
    public boolean dispatchTouchEvent(android.view.MotionEvent event) { return false; }

    /** No touch on a TV: as Android's, a touch outside a cancelable dialog would cancel it, none arrives. */
    public boolean onTouchEvent(android.view.MotionEvent event) { return false; }
    public boolean dispatchTrackballEvent(android.view.MotionEvent event) { return false; }
    public boolean dispatchGenericMotionEvent(android.view.MotionEvent event) { return false; }
    public boolean dispatchPopulateAccessibilityEvent(android.view.accessibility.AccessibilityEvent event) { return false; }
    public android.view.View onCreatePanelView(int featureId) { return null; }
    public boolean onCreatePanelMenu(int featureId, android.view.Menu menu) { return false; }
    public boolean onPreparePanel(int featureId, android.view.View view, android.view.Menu menu) { return true; }
    public boolean onMenuOpened(int featureId, android.view.Menu menu) { return true; }
    public boolean onMenuItemSelected(int featureId, android.view.MenuItem item) { return false; }
    public void onWindowAttributesChanged(android.view.WindowManager.LayoutParams params) {}
    public void onContentChanged() {}
    public void onWindowFocusChanged(boolean hasFocus) {}
    public void onAttachedToWindow() {}
    public void onDetachedFromWindow() {}
    public void onPanelClosed(int featureId, android.view.Menu menu) {}
    public boolean onSearchRequested() { return false; }
    public android.view.ActionMode onWindowStartingActionMode(android.view.ActionMode.Callback callback) { return null; }
    public void onActionModeStarted(android.view.ActionMode mode) {}
    public void onActionModeFinished(android.view.ActionMode mode) {}
    public boolean onKeyLongPress(int keyCode, android.view.KeyEvent event) { return false; }
    public boolean onKeyMultiple(int keyCode, int repeatCount, android.view.KeyEvent event) { return false; }

}
