// SPDX-License-Identifier: GPL-3.0-or-later
// The package manager of a headless runtime: there is no launcher and no other app to start. Plugins
// that "restart the app" (getLaunchIntentForPackage, then startActivity and Runtime.exit) get no
// intent and so skip the restart; the native app reloads a plugin after its settings close instead.
// No activity or feature is installed, so queries find nothing, as for a package that has none.
package android.content.pm;

import android.content.ComponentName;
import android.content.Intent;

public class PackageManager {
    public static final int GET_META_DATA = 0x80;
    public static final int PERMISSION_GRANTED = 0, PERMISSION_DENIED = -1;
    public static final int COMPONENT_ENABLED_STATE_DEFAULT = 0, COMPONENT_ENABLED_STATE_ENABLED = 1,
            COMPONENT_ENABLED_STATE_DISABLED = 2;
    public static final int DONT_KILL_APP = 1;
    public static final String FEATURE_LEANBACK = "android.software.leanback", FEATURE_TELEVISION = "android.hardware.type.television";

    public static class NameNotFoundException extends Exception {
        private static final long serialVersionUID = 1L;

        public NameNotFoundException() {}

        public NameNotFoundException(String name) {
            super(name);
        }
    }

    /** No launchable activity on webOS: always null (Android returns null for such packages too). */
    public Intent getLaunchIntentForPackage(String packageName) {
        return null;
    }

    /** The device is a TV: the leanback and television features are present, nothing else. */
    public boolean hasSystemFeature(String name) {
        return FEATURE_LEANBACK.equals(name) || FEATURE_TELEVISION.equals(name);
    }

    public ActivityInfo getActivityInfo(ComponentName component, int flags) throws NameNotFoundException {
        throw new NameNotFoundException(component == null ? null : component.flattenToString());
    }

    public java.util.List<ResolveInfo> queryIntentActivities(Intent intent, int flags) {
        return new java.util.ArrayList<>();
    }

    public ResolveInfo resolveActivity(Intent intent, int flags) {
        return null;
    }

    public int getComponentEnabledSetting(ComponentName componentName) {
        return COMPONENT_ENABLED_STATE_DEFAULT;
    }

    public void setComponentEnabledSetting(ComponentName componentName, int newState, int flags) {}
}
