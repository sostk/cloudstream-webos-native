// SPDX-License-Identifier: GPL-3.0-or-later
// No window system exists in the headless runtime. Activities are created only by
// org.csweb.compat.HeadlessActivities (for plugins that require an Activity-typed context); the
// constructor fails anywhere else so nothing can pretend to open a real screen.
package android.app;

public class Activity extends android.view.ContextThemeWrapper implements android.view.Window.Callback, android.view.KeyEvent.Callback {
    public Activity() {
        if (!org.csweb.compat.HeadlessActivities.constructing()) throw org.csweb.compat.Unsupported.of("android.app.Activity");
    }

    /** CloudStream's application (CloudStreamApp), set by HeadlessActivities; AndroidX's ViewModelStore needs it. */
    private Application application;

    public final Application getApplication() {
        return application;
    }

    /**
     * True while the activity stands in for CloudStream's MainActivity during a settings request
     * (HeadlessActivities.setShowing). Otherwise it reports itself finishing and destroyed, so UI a plugin
     * guards with those checks does not open while it loads. No constructor runs: false until set.
     */
    private volatile boolean showing;

    public boolean isFinishing() {
        return !showing;
    }

    public boolean isDestroyed() {
        return !showing;
    }

    public void finish() {}

    /** The UI thread is the runtime's main looper (android.os.Looper): now if on it, else posted there. */
    public void runOnUiThread(Runnable action) {
        android.os.Looper main = android.os.Looper.getMainLooper();
        if (main.isCurrentThread()) action.run();
        else new android.os.Handler(main).post(action);
    }

    public android.content.Intent getIntent() {
        return new android.content.Intent();
    }

    // What AndroidX's ComponentActivity and FragmentActivity call on the framework activity (as `super`
    // or on themselves). The lifecycle callbacks do what Android's base class does for a headless
    // screen: nothing. There is no previous instance or configuration change.

    private android.view.Window window;

    public android.view.Window getWindow() {
        if (window == null) {
            window = new android.view.Window(this);
            window.setCallback(this);
        }
        return window;
    }

    // ---- Window.Callback: what a window tells its owner. Nothing reaches these but the runtime's own
    // calls (no touch, menus, panels or search on the TV plane); they do what Android's base class does.
        public boolean dispatchTouchEvent(android.view.MotionEvent event) { return false; }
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


    public android.view.LayoutInflater getLayoutInflater() {
        return android.view.LayoutInflater.from(this);
    }

    public <T extends android.view.View> T findViewById(int id) {
        return getWindow().findViewById(id);
    }

    public void setContentView(android.view.View view) {
        getWindow().setContentView(view);
    }

    public void setContentView(android.view.View view, android.view.ViewGroup.LayoutParams params) {
        if (view != null && params != null) view.setLayoutParams(params);
        getWindow().setContentView(view);
    }

    public void setContentView(int layoutResID) {
        setContentView(getLayoutInflater().inflate(layoutResID, null));
    }

    public void addContentView(android.view.View view, android.view.ViewGroup.LayoutParams params) {
        getWindow().addContentView(view, params);
    }

    private final java.util.List<Application.ActivityLifecycleCallbacks> lifecycleCallbacks = new java.util.concurrent.CopyOnWriteArrayList<>();

    public void registerActivityLifecycleCallbacks(Application.ActivityLifecycleCallbacks callback) {
        lifecycleCallbacks.add(callback);
    }

    public void unregisterActivityLifecycleCallbacks(Application.ActivityLifecycleCallbacks callback) {
        lifecycleCallbacks.remove(callback);
    }

    /**
     * Tells the lifecycle callbacks (this activity's, then the application's, as Android orders them) that
     * this activity moved: "created", "started", "resumed", "paused", "stopped" or "destroyed". Called by
     * HeadlessActivities, which moves the runtime's live activities; not part of Android's API.
     */
    public final void cswebDispatchLifecycle(String phase) {
        java.util.List<Application.ActivityLifecycleCallbacks> all = new java.util.ArrayList<>(lifecycleCallbacks);
        if (application != null) all.addAll(application.lifecycleCallbacks());
        for (Application.ActivityLifecycleCallbacks c : all) {
            switch (phase) {
                case "created": c.onActivityPreCreated(this, null); c.onActivityCreated(this, null); c.onActivityPostCreated(this, null); break;
                case "started": c.onActivityPreStarted(this); c.onActivityStarted(this); c.onActivityPostStarted(this); break;
                case "resumed": c.onActivityPreResumed(this); c.onActivityResumed(this); c.onActivityPostResumed(this); break;
                case "paused": c.onActivityPrePaused(this); c.onActivityPaused(this); c.onActivityPostPaused(this); break;
                case "stopped": c.onActivityPreStopped(this); c.onActivityStopped(this); c.onActivityPostStopped(this); break;
                case "destroyed": c.onActivityPreDestroyed(this); c.onActivityDestroyed(this); c.onActivityPostDestroyed(this); break;
                default: throw new IllegalArgumentException(phase);
            }
        }
    }

    public Object getLastNonConfigurationInstance() {
        return null;
    }

    public boolean isChangingConfigurations() {
        return false;
    }

    protected void onCreate(android.os.Bundle savedInstanceState) {}
    protected void onStart() {}
    protected void onRestart() {}
    protected void onResume() {}
    protected void onPostResume() {}
    protected void onPause() {}
    protected void onStop() {}
    protected void onDestroy() {}
    protected void onSaveInstanceState(android.os.Bundle outState) {}
    protected void onNewIntent(android.content.Intent intent) {}
    protected void onActivityResult(int requestCode, int resultCode, android.content.Intent data) {}
    protected void onUserLeaveHint() {}
    public void onBackPressed() {}
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {}
    public void onTrimMemory(int level) {}
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {}
    public void invalidateOptionsMenu() {}
    public void reportFullyDrawn() {}

    public boolean dispatchKeyEvent(android.view.KeyEvent event) {
        return false;
    }

    public boolean onKeyDown(int keyCode, android.view.KeyEvent event) {
        if (keyCode == android.view.KeyEvent.KEYCODE_BACK) {
            event.startTracking();
            return true;
        }
        return false;
    }

    public boolean onKeyUp(int keyCode, android.view.KeyEvent event) {
        if (keyCode == android.view.KeyEvent.KEYCODE_BACK) {
            onBackPressed();
            return true;
        }
        return false;
    }

    public boolean dispatchKeyShortcutEvent(android.view.KeyEvent event) {
        return false;
    }

    public android.view.View onCreateView(String name, android.content.Context context, android.util.AttributeSet attrs) {
        return null;
    }

    public android.view.View onCreateView(android.view.View parent, String name, android.content.Context context,
                                          android.util.AttributeSet attrs) {
        return null;
    }

    /** No other screen can be opened from the runtime: said, never pretended. */
    public void startActivityForResult(android.content.Intent intent, int requestCode) {
        startActivityForResult(intent, requestCode, null);
    }

    public void startActivityForResult(android.content.Intent intent, int requestCode, android.os.Bundle options) {
        throw org.csweb.compat.Unsupported.of("Activity.startActivityForResult");
    }
}
