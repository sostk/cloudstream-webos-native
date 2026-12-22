// SPDX-License-Identifier: GPL-3.0-or-later
// Type only: no content provider changes in the runtime (android.content.ContentResolver).
package android.database;

public abstract class ContentObserver {
    private final android.os.Handler handler;

    public ContentObserver(android.os.Handler handler) {
        this.handler = handler;
    }

    public boolean deliverSelfNotifications() { return false; }
    public void onChange(boolean selfChange) {}
    public void onChange(boolean selfChange, android.net.Uri uri) { onChange(selfChange); }
}
