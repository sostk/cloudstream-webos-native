// SPDX-License-Identifier: GPL-3.0-or-later
// There are no content providers in the runtime: observers are never notified (nothing changes), and
// queries say they are unsupported.
package android.content;

public class ContentResolver {
    public final void registerContentObserver(android.net.Uri uri, boolean notifyForDescendants, android.database.ContentObserver observer) {}

    public final void unregisterContentObserver(android.database.ContentObserver observer) {}

    public final java.io.InputStream openInputStream(android.net.Uri uri) throws java.io.FileNotFoundException {
        throw new java.io.FileNotFoundException("No content provider: " + uri);
    }
}
