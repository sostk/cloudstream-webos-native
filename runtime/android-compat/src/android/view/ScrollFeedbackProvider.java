// SPDX-License-Identifier: GPL-3.0-or-later
// Generated from the calls AndroidX and Compose make (headless: nothing is drawn); see docs/runtime/compose.md.
package android.view;

public interface ScrollFeedbackProvider {
    public static android.view.ScrollFeedbackProvider createProvider(android.view.View p0) { throw org.csweb.compat.Unsupported.of("ScrollFeedbackProvider"); }
    void onScrollLimit(int p0, int p1, int p2, boolean p3);
    void onScrollProgress(int p0, int p1, int p2, int p3);
    void onSnapToItem(int p0, int p1, int p2);
}
