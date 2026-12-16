// SPDX-License-Identifier: GPL-3.0-or-later
// What kind of device this is: a television, which is what plugins (and CloudStream's own isTv check) ask.
package android.app;

import android.content.res.Configuration;

public class UiModeManager {
    /** Package-private as on Android, where only Context.getSystemService makes one. */
    UiModeManager() {}

    private static final UiModeManager INSTANCE = new UiModeManager();

    /** For Context.getSystemService (not an Android method). */
    public static UiModeManager csweb() {
        return INSTANCE;
    }

    public int getCurrentModeType() {
        return Configuration.UI_MODE_TYPE_TELEVISION;
    }
}
