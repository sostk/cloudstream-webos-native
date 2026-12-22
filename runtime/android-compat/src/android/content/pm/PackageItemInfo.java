// SPDX-License-Identifier: GPL-3.0-or-later
package android.content.pm;

public class PackageItemInfo {
    public String name, packageName;
    public int labelRes, icon;
    public CharSequence nonLocalizedLabel;
    public android.os.Bundle metaData;

    public CharSequence loadLabel(PackageManager pm) {
        return nonLocalizedLabel != null ? nonLocalizedLabel : name != null ? name : packageName;
    }
}
