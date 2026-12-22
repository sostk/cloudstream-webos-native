// SPDX-License-Identifier: GPL-3.0-or-later
// android.content.Intent as a plain value object (action, data URI, flags, extras). Context.startActivity
// delivers only ACTION_VIEW of a web link (shown to the viewer by the app) and treats a restart of the app's
// task as done; building any intent is harmless.
package android.content;

import android.net.Uri;

public class Intent implements android.os.Parcelable {
    /** Intents never cross a process here (android.os.Parcelable), so none is ever read from a Parcel. */
    public static final android.os.Parcelable.Creator<Intent> CREATOR = new android.os.Parcelable.Creator<Intent>() {
        @Override public Intent createFromParcel(android.os.Parcel in) { throw org.csweb.compat.Unsupported.of("Parcel"); }
        @Override public Intent[] newArray(int size) { return new Intent[size]; }
    };

    public static final String ACTION_VIEW = "android.intent.action.VIEW";
    public static final String ACTION_MAIN = "android.intent.action.MAIN";
    public static final String CATEGORY_LAUNCHER = "android.intent.category.LAUNCHER";
    public static final int FLAG_ACTIVITY_NEW_TASK = 0x10000000;
    public static final int FLAG_ACTIVITY_CLEAR_TASK = 0x00008000;
    public static final int FLAG_ACTIVITY_CLEAR_TOP = 0x04000000;

    private String action;
    private Uri data;
    private ComponentName component;
    private int flags;
    private android.os.Bundle extras;
    private String type;
    private java.util.Set<String> categories;
    private android.content.ClipData clip;

    public Intent() {}

    public Intent(String action) {
        this.action = action;
    }

    public Intent(String action, Uri uri) {
        this.action = action;
        this.data = uri;
    }

    /**
     * The intent that restarts an app's task (a plugin's "restart the app" after saving settings).
     * Context.startActivity treats it as done: the native app loads the plugin again when its
     * settings close, which is what the restart is for.
     */
    public static Intent makeRestartActivityTask(ComponentName mainActivity) {
        Intent i = new Intent(ACTION_MAIN);
        i.component = mainActivity;
        i.flags = FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TASK;
        return i;
    }

    public static Intent makeMainActivity(ComponentName mainActivity) {
        Intent i = new Intent(ACTION_MAIN);
        i.component = mainActivity;
        return i;
    }

    public ComponentName getComponent() {
        return component;
    }

    public Intent setComponent(ComponentName component) {
        this.component = component;
        return this;
    }

    /** A restart of the app's task (makeRestartActivityTask). */
    public boolean isRestartTask() {
        return ACTION_MAIN.equals(action) && (flags & FLAG_ACTIVITY_CLEAR_TASK) != 0;
    }

    public Uri getData() {
        return data;
    }

    public String getDataString() {
        return data == null ? null : data.toString();
    }

    public Intent setData(Uri data) {
        this.data = data;
        return this;
    }

    public int getFlags() {
        return flags;
    }

    public Intent setFlags(int flags) {
        this.flags = flags;
        return this;
    }

    public Intent addFlags(int flags) {
        this.flags |= flags;
        return this;
    }

    public String getAction() {
        return action;
    }

    public Intent setAction(String action) {
        this.action = action;
        return this;
    }

    private android.os.Bundle extras() {
        if (extras == null) extras = new android.os.Bundle();
        return extras;
    }

    public Intent putExtra(String name, String value) { extras().putString(name, value); return this; }
    public Intent putExtra(String name, int value) { extras().putInt(name, value); return this; }
    public Intent putExtra(String name, long value) { extras().putLong(name, value); return this; }
    public Intent putExtra(String name, boolean value) { extras().putBoolean(name, value); return this; }
    public Intent putExtra(String name, int[] value) { extras().putIntArray(name, value); return this; }
    public Intent putExtra(String name, String[] value) { extras().putStringArray(name, value); return this; }
    public Intent putExtra(String name, android.os.Bundle value) { extras().putBundle(name, value); return this; }
    public Intent putExtra(String name, android.os.Parcelable value) { extras().putParcelable(name, value); return this; }
    public Intent putExtra(String name, java.io.Serializable value) { extras().putSerializable(name, value); return this; }

    public Intent putExtras(android.os.Bundle bundle) {
        if (bundle != null) extras().putAll(bundle);
        return this;
    }

    public void removeExtra(String name) {
        if (extras != null) extras.remove(name);
    }

    public boolean hasExtra(String name) { return extras != null && extras.containsKey(name); }

    /** A copy of the extras, or null when there are none, as on Android. */
    public android.os.Bundle getExtras() { return extras == null ? null : new android.os.Bundle(extras); }

    public void setExtrasClassLoader(ClassLoader loader) {
        if (extras != null) extras.setClassLoader(loader);
    }

    public String getStringExtra(String name) { return extras == null ? null : extras.getString(name); }
    public int getIntExtra(String name, int defaultValue) { return extras == null ? defaultValue : extras.getInt(name, defaultValue); }
    public boolean getBooleanExtra(String name, boolean defaultValue) { return extras == null ? defaultValue : extras.getBoolean(name, defaultValue); }
    public int[] getIntArrayExtra(String name) { return extras == null ? null : extras.getIntArray(name); }
    public String[] getStringArrayExtra(String name) { return extras == null ? null : extras.getStringArray(name); }
    public android.os.Bundle getBundleExtra(String name) { return extras == null ? null : extras.getBundle(name); }
    public <T extends android.os.Parcelable> T getParcelableExtra(String name) { return extras == null ? null : extras.<T>getParcelable(name); }

    public String getType() { return type; }

    public Intent setType(String type) {
        this.type = type;
        return this;
    }

    public Intent addCategory(String category) {
        if (categories == null) categories = new java.util.LinkedHashSet<>();
        categories.add(category);
        return this;
    }

    public java.util.Set<String> getCategories() { return categories; }

    public Intent setClassName(String packageName, String className) {
        component = new ComponentName(packageName, className);
        return this;
    }

    public android.content.ClipData getClipData() { return clip; }
    public void setClipData(android.content.ClipData clip) { this.clip = clip; }

    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(android.os.Parcel dest, int flags) { throw org.csweb.compat.Unsupported.of("Parcel"); }
}
