// SPDX-License-Identifier: GPL-3.0-or-later
// A clipboard inside the plugin runtime only: what a plugin copies, it (or another plugin) can paste,
// but the TV has no clipboard shared with the app or other apps, so it goes no further.
package android.content;

public class ClipboardManager {
    private static final ClipboardManager INSTANCE = new ClipboardManager();
    private ClipData clip;
    private boolean noted;

    public static ClipboardManager csweb() {
        return INSTANCE;
    }

    public synchronized void setPrimaryClip(ClipData clip) {
        if (clip == null) throw new NullPointerException("clip");
        this.clip = clip;
        if (!noted) {
            noted = true;
            android.util.Log.i("csweb", "clipboard: kept in the plugin runtime only (the TV shares none)");
        }
    }

    public synchronized ClipData getPrimaryClip() {
        return clip;
    }

    public synchronized ClipDescription getPrimaryClipDescription() {
        ClipData clip = getPrimaryClip();
        return clip == null ? null : clip.getDescription();
    }

    public synchronized boolean hasPrimaryClip() {
        return clip != null;
    }

    public synchronized void clearPrimaryClip() {
        clip = null;
    }
}
