// SPDX-License-Identifier: GPL-3.0-or-later
package android.content.pm;

public class ResolveInfo {
    public ActivityInfo activityInfo;
    public ServiceInfo serviceInfo;
    public int priority, match;

    public CharSequence loadLabel(PackageManager pm) {
        ComponentInfo ci = activityInfo != null ? activityInfo : serviceInfo;
        return ci == null ? "" : ci.loadLabel(pm);
    }
}
