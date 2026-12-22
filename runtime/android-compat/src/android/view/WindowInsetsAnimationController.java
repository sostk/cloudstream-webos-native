// SPDX-License-Identifier: GPL-3.0-or-later
// Generated from the calls AndroidX and Compose make (headless: nothing is drawn); see docs/runtime/compose.md.
package android.view;

public interface WindowInsetsAnimationController {
    void finish(boolean p0);
    float getCurrentAlpha();
    float getCurrentFraction();
    android.graphics.Insets getCurrentInsets();
    android.graphics.Insets getHiddenStateInsets();
    android.graphics.Insets getShownStateInsets();
    int getTypes();
    boolean isCancelled();
    boolean isFinished();
    boolean isReady();
    void setInsetsAndAlpha(android.graphics.Insets p0, float p1, float p2);
}
