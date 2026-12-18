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

    public abstract SharedPreferences getSharedPreferences(String name, int mode);

    public abstract Context getApplicationContext();

    public abstract String getPackageName();

    public abstract File getFilesDir();

    public abstract File getCacheDir();

    public abstract ClassLoader getClassLoader();

    public String getString(int resId) {
        return getResources().getString(resId);
    }

    public final CharSequence getText(int resId) {
        return getResources().getText(resId);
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
        if (LAYOUT_INFLATER_SERVICE.equals(name)) return android.view.LayoutInflater.from(this);
        if (ACTIVITY_SERVICE.equals(name)) return android.app.ActivityManager.csweb();
        if (UI_MODE_SERVICE.equals(name)) return android.app.UiModeManager.csweb();
        if (INPUT_METHOD_SERVICE.equals(name)) return android.view.inputmethod.InputMethodManager.csweb();
        if (CLIPBOARD_SERVICE.equals(name)) return ClipboardManager.csweb();
        return null;  // Android returns null for unknown services
    }
}
