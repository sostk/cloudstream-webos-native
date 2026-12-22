// SPDX-License-Identifier: GPL-3.0-or-later
// The subset of android.content.Context that headless plugin code uses. Methods keep the Android
// SDK signatures; anything without a headless meaning throws org.csweb.compat.Unsupported.
package android.content;

import java.io.File;

public abstract class Context {
    public static final int MODE_PRIVATE = 0;
    public static final String LAYOUT_INFLATER_SERVICE = "layout_inflater";
    public static final String ACTIVITY_SERVICE = "activity";
    public static final String UI_MODE_SERVICE = "uimode";
    public static final String INPUT_METHOD_SERVICE = "input_method";
    public static final String CLIPBOARD_SERVICE = "clipboard";
    public static final String WINDOW_SERVICE = "window";
    public static final String ACCESSIBILITY_SERVICE = "accessibility";
    public static final String AUTOFILL_MANAGER_SERVICE = "autofill";
    public static final String TEXT_CLASSIFICATION_SERVICE = "textclassification";

    private android.view.LayoutInflater inflater;

    public abstract SharedPreferences getSharedPreferences(String name, int mode);

    public abstract Context getApplicationContext();

    public abstract String getPackageName();

    public abstract File getFilesDir();

    public abstract File getCacheDir();

    public abstract ClassLoader getClassLoader();

    // --- themes and styled attributes. There is no theme engine: themes resolve no attribute, so
    // styled attributes are empty and every read gives the caller's default (as for an unset attribute).

    private android.content.res.Resources.Theme theme;

    public android.content.res.Resources.Theme getTheme() {
        if (theme == null) theme = getResources().newTheme();
        return theme;
    }

    public void setTheme(int resid) {
        getTheme().applyStyle(resid, true);
    }

    public final android.content.res.TypedArray obtainStyledAttributes(int[] attrs) {
        return getTheme().obtainStyledAttributes(attrs);
    }

    public final android.content.res.TypedArray obtainStyledAttributes(int resid, int[] attrs) {
        return getTheme().obtainStyledAttributes(resid, attrs);
    }

    public final android.content.res.TypedArray obtainStyledAttributes(android.util.AttributeSet set, int[] attrs) {
        return getTheme().obtainStyledAttributes(set, attrs, 0, 0);
    }

    public final android.content.res.TypedArray obtainStyledAttributes(android.util.AttributeSet set, int[] attrs,
                                                                        int defStyleAttr, int defStyleRes) {
        return getTheme().obtainStyledAttributes(set, attrs, defStyleAttr, defStyleRes);
    }

    /** The same context: the runtime has one configuration (the TV plane's), so nothing changes. */
    public Context createConfigurationContext(android.content.res.Configuration overrideConfiguration) {
        return new ContextWrapper(this);
    }

    public void registerComponentCallbacks(ComponentCallbacks callback) {}

    public void unregisterComponentCallbacks(ComponentCallbacks callback) {}

    /** No broadcasts reach the runtime: nothing is delivered and no sticky intent is returned. */
    public Intent registerReceiver(BroadcastReceiver receiver, IntentFilter filter) {
        return null;
    }

    public Intent registerReceiver(BroadcastReceiver receiver, IntentFilter filter, int flags) {
        return null;
    }

    public void unregisterReceiver(BroadcastReceiver receiver) {}

    /** The runtime holds only network access; any other permission is denied, as for an app without it. */
    public int checkSelfPermission(String permission) {
        return "android.permission.INTERNET".equals(permission) || "android.permission.ACCESS_NETWORK_STATE".equals(permission)
                ? android.content.pm.PackageManager.PERMISSION_GRANTED : android.content.pm.PackageManager.PERMISSION_DENIED;
    }

    public int checkPermission(String permission, int pid, int uid) {
        return checkSelfPermission(permission);
    }

    private static final ContentResolver CONTENT_RESOLVER = new ContentResolver();

    public ContentResolver getContentResolver() {
        return CONTENT_RESOLVER;
    }

    /** As Android's: the service a class names (Context.getSystemServiceName), or null. */
    @SuppressWarnings("unchecked")
    public final <T> T getSystemService(Class<T> serviceClass) {
        String name = getSystemServiceName(serviceClass);
        return name == null ? null : (T) getSystemService(name);
    }

    public String getSystemServiceName(Class<?> serviceClass) {
        if (serviceClass == android.view.LayoutInflater.class) return LAYOUT_INFLATER_SERVICE;
        if (serviceClass == android.app.ActivityManager.class) return ACTIVITY_SERVICE;
        if (serviceClass == android.app.UiModeManager.class) return UI_MODE_SERVICE;
        if (serviceClass == android.view.inputmethod.InputMethodManager.class) return INPUT_METHOD_SERVICE;
        if (serviceClass == ClipboardManager.class) return CLIPBOARD_SERVICE;
        if (serviceClass == android.view.WindowManager.class) return WINDOW_SERVICE;
        if (serviceClass == android.view.autofill.AutofillManager.class) return AUTOFILL_MANAGER_SERVICE;
        if (serviceClass == android.view.accessibility.AccessibilityManager.class) return ACCESSIBILITY_SERVICE;
        return null;
    }

    public String getString(int resId) {
        return getResources().getString(resId);
    }

    public final CharSequence getText(int resId) {
        return getResources().getText(resId);
    }

    public final android.graphics.drawable.Drawable getDrawable(int id) {
        return getResources().getDrawable(id, getTheme());
    }

    public final int getColor(int id) {
        return getResources().getColor(id, getTheme());
    }

    public final android.content.res.ColorStateList getColorStateList(int id) {
        return getResources().getColorStateList(id, getTheme());
    }

    public android.content.res.Resources getResources() {
        return android.content.res.Resources.getSystem();
    }

    /** The application's assets (org.csweb.compat.AppAssets): cloudstream.jar's, as the APK's on Android. */
    public android.content.res.AssetManager getAssets() {
        return org.csweb.compat.AppAssets.get();
    }

    public android.content.pm.PackageManager getPackageManager() {
        return PACKAGE_MANAGER;
    }

    private static final android.content.pm.PackageManager PACKAGE_MANAGER = new android.content.pm.PackageManager();

    /**
     * Only "open this web page" (ACTION_VIEW of an http or https link, a login page in plugin settings):
     * the native app shows the link to the viewer, who opens it on a phone. A TV app cannot open
     * another app's activity; any other intent is unsupported.
     */
    public void startActivity(Intent intent) {
        android.net.Uri data = intent == null ? null : intent.getData();
        String scheme = data == null ? null : data.getScheme();
        if (Intent.ACTION_VIEW.equals(intent == null ? null : intent.getAction())
                && ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))) {
            org.csweb.compat.ui.UiHost.get("Context.startActivity").openUrl(data.toString());
            return;
        }
        // "Restart the app" after a plugin saved its settings: the native app loads the plugin again
        // when the settings close (extensions_screen.cpp), so the restart has already been arranged.
        if (intent != null && intent.isRestartTask()) return;
        throw org.csweb.compat.Unsupported.of("Context.startActivity");
    }

    public Object getSystemService(String name) {
        if (LAYOUT_INFLATER_SERVICE.equals(name)) {
            // One per context, as Android's: factories set on it stay with it.
            synchronized (this) {
                if (inflater == null) inflater = android.view.LayoutInflater.cswebCreate(this);
                return inflater;
            }
        }
        if (WINDOW_SERVICE.equals(name)) return android.view.WindowManager.csweb();
        if (ACCESSIBILITY_SERVICE.equals(name)) return android.view.accessibility.AccessibilityManager.csweb();
        if (ACTIVITY_SERVICE.equals(name)) return android.app.ActivityManager.csweb();
        if (UI_MODE_SERVICE.equals(name)) return android.app.UiModeManager.csweb();
        if (INPUT_METHOD_SERVICE.equals(name)) return android.view.inputmethod.InputMethodManager.csweb();
        if (CLIPBOARD_SERVICE.equals(name)) return ClipboardManager.csweb();
        if (AUTOFILL_MANAGER_SERVICE.equals(name)) return android.view.autofill.AutofillManager.csweb();
        return null;  // Android returns null for unknown services
    }
}
