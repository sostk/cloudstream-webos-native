// SPDX-License-Identifier: GPL-3.0-or-later
package android.content.pm;

public class ApplicationInfo extends PackageItemInfo {
    public static final int FLAG_DEBUGGABLE = 1 << 1, FLAG_SUPPORTS_RTL = 1 << 22;
    public int flags, targetSdkVersion, minSdkVersion, uid;
    public String dataDir, sourceDir, processName, className;
}
