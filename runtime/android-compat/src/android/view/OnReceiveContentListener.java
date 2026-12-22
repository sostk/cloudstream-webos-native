// SPDX-License-Identifier: GPL-3.0-or-later
// Type only: no content (paste, drag and drop) is received in the runtime.
package android.view;

public interface OnReceiveContentListener {
    ContentInfo onReceiveContent(View view, ContentInfo payload);
}
