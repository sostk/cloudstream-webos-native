// SPDX-License-Identifier: GPL-3.0-or-later
package org.csweb.compat;

import android.content.res.AssetManager;

import java.io.File;

/**
 * The application's assets: on Android, an application context's AssetManager reads the app's APK. Here
 * the app is cloudstream.jar on the class path, which keeps the one asset the runtime needs
 * (runtime/make_dist.py KEEP_ASSETS: OkHttp's Public Suffix List). Plugins' own assets come from their
 * archives' AssetManager (PluginManager's addAssetPath), not from here.
 */
public final class AppAssets {
    private static AssetManager assets;

    private AppAssets() {}

    public static synchronized AssetManager get() {
        if (assets == null) {
            AssetManager a = new AssetManager();
            String cp = System.getProperty("java.class.path", "");
            for (String entry : cp.split(File.pathSeparator)) {
                if (new File(entry).getName().equals("cloudstream.jar")) a.addAssetPath(entry);
            }
            assets = a;
        }
        return assets;
    }

    private static android.content.res.Resources resources;

    /**
     * CloudStream's resources: the resource table and compiled XML that make_dist keeps in cloudstream.jar
     * (no images). Without them (an older runtime), the system's, which have none.
     */
    public static synchronized android.content.res.Resources resources() {
        if (resources == null) {
            AssetManager a = get();
            resources = a.resourceTable() != null ? new android.content.res.Resources(a, null, null)
                    : android.content.res.Resources.getSystem();
        }
        return resources;
    }

    private static final int ATTR_THEME = 0x01010000;
    private static Integer applicationTheme;

    /** The android:theme of the manifest's <application>, or 0. */
    public static synchronized int applicationTheme() {
        if (applicationTheme == null) {
            applicationTheme = 0;
            try {
                byte[] manifest = get().readEntry("AndroidManifest.xml");
                if (manifest != null) {
                    org.csweb.compat.res.BinaryXmlParser p = new org.csweb.compat.res.BinaryXmlParser(manifest, get().resourceTable());
                    for (int t = p.next(); t != org.xmlpull.v1.XmlPullParser.END_DOCUMENT; t = p.next()) {
                        if (t != org.xmlpull.v1.XmlPullParser.START_TAG || !"application".equals(p.getName())) continue;
                        for (int i = 0; i < p.getAttributeCount(); i++) {
                            if (p.getAttributeNameResource(i) == ATTR_THEME) applicationTheme = p.getAttributeResourceValue(i, 0);
                        }
                        break;
                    }
                }
            } catch (Exception e) {
                android.util.Log.w("AppAssets", "AndroidManifest.xml could not be read: " + e);
            }
        }
        return applicationTheme;
    }
}
