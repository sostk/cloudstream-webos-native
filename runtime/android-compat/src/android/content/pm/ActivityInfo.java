// SPDX-License-Identifier: GPL-3.0-or-later
package android.content.pm;

public class ActivityInfo extends ComponentInfo {
    public int configChanges, flags, theme, screenOrientation = -1;
    public String permission, taskAffinity, parentActivityName;
}
