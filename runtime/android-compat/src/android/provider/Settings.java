// SPDX-License-Identifier: GPL-3.0-or-later
package android.provider;

import android.content.ContentResolver;
import android.net.Uri;

/**
 * The device settings, headless: a store with nothing set. As on Android, a read with a default gives
 * the default and one without throws SettingNotFoundException, so code falls back as on a device that
 * never set the value (Compose's animation scale is then 1, password characters are not shown).
 * Writes are refused: plugins cannot change device settings.
 */
public final class Settings {
    private Settings() {}

    public static class SettingNotFoundException extends android.util.AndroidException {
        private static final long serialVersionUID = 1L;

        public SettingNotFoundException(String msg) { super(msg); }
    }

    /** What Global, Secure and System share: reads of a store with nothing in it. */
    public static class NameValueTable {
        public static final String NAME = "name";
        public static final String VALUE = "value";

        static Uri uri(String table, String name) { return Uri.parse("content://settings/" + table + "/" + name); }

        static SettingNotFoundException missing(String name) { return new SettingNotFoundException(name); }
    }

    public static final class Global extends NameValueTable {
        public static final Uri CONTENT_URI = Uri.parse("content://settings/global");
        public static final String ANIMATOR_DURATION_SCALE = "animator_duration_scale";
        public static final String TRANSITION_ANIMATION_SCALE = "transition_animation_scale";
        public static final String WINDOW_ANIMATION_SCALE = "window_animation_scale";
        public static final String AUTO_TIME = "auto_time";
        public static final String DEVICE_NAME = "device_name";

        public static Uri getUriFor(String name) { return uri("global", name); }

        public static String getString(ContentResolver cr, String name) { return null; }

        public static int getInt(ContentResolver cr, String name, int def) { return def; }

        public static int getInt(ContentResolver cr, String name) throws SettingNotFoundException { throw missing(name); }

        public static long getLong(ContentResolver cr, String name, long def) { return def; }

        public static long getLong(ContentResolver cr, String name) throws SettingNotFoundException { throw missing(name); }

        public static float getFloat(ContentResolver cr, String name, float def) { return def; }

        public static float getFloat(ContentResolver cr, String name) throws SettingNotFoundException { throw missing(name); }

        public static boolean putString(ContentResolver cr, String name, String value) { return false; }

        public static boolean putInt(ContentResolver cr, String name, int value) { return false; }

        public static boolean putFloat(ContentResolver cr, String name, float value) { return false; }
    }

    public static final class Secure extends NameValueTable {
        public static final Uri CONTENT_URI = Uri.parse("content://settings/secure");
        public static final String ANDROID_ID = "android_id";
        public static final String DEFAULT_INPUT_METHOD = "default_input_method";
        public static final String ENABLED_ACCESSIBILITY_SERVICES = "enabled_accessibility_services";
        public static final String ACCESSIBILITY_ENABLED = "accessibility_enabled";

        public static Uri getUriFor(String name) { return uri("secure", name); }

        public static String getString(ContentResolver cr, String name) { return null; }

        public static int getInt(ContentResolver cr, String name, int def) { return def; }

        public static int getInt(ContentResolver cr, String name) throws SettingNotFoundException { throw missing(name); }

        public static long getLong(ContentResolver cr, String name, long def) { return def; }

        public static float getFloat(ContentResolver cr, String name, float def) { return def; }

        public static boolean putString(ContentResolver cr, String name, String value) { return false; }

        public static boolean putInt(ContentResolver cr, String name, int value) { return false; }
    }

    public static final class System extends NameValueTable {
        public static final Uri CONTENT_URI = Uri.parse("content://settings/system");
        public static final Uri DEFAULT_NOTIFICATION_URI = getUriFor("notification_sound");
        public static final Uri DEFAULT_RINGTONE_URI = getUriFor("ringtone");
        public static final Uri DEFAULT_ALARM_ALERT_URI = getUriFor("alarm_alert");
        public static final String TEXT_SHOW_PASSWORD = "show_password";
        public static final String TIME_12_24 = "time_12_24";
        public static final String FONT_SCALE = "font_scale";

        public static Uri getUriFor(String name) { return uri("system", name); }

        public static String getString(ContentResolver cr, String name) { return null; }

        public static int getInt(ContentResolver cr, String name, int def) { return def; }

        public static int getInt(ContentResolver cr, String name) throws SettingNotFoundException { throw missing(name); }

        public static long getLong(ContentResolver cr, String name, long def) { return def; }

        public static float getFloat(ContentResolver cr, String name, float def) { return def; }

        public static float getFloat(ContentResolver cr, String name) throws SettingNotFoundException { throw missing(name); }

        public static boolean putString(ContentResolver cr, String name, String value) { return false; }

        public static boolean putInt(ContentResolver cr, String name, int value) { return false; }

        public static boolean canWrite(android.content.Context context) { return false; }
    }
}
