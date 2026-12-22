// SPDX-License-Identifier: GPL-3.0-or-later
// Generated from the calls AndroidX and Compose make (headless: nothing is drawn); see docs/runtime/compose.md.
package android.view;

public interface WindowInsetsController {
    void addOnControllableInsetsChangedListener(android.view.WindowInsetsController.OnControllableInsetsChangedListener p0);
    void controlWindowInsetsAnimation(int p0, long p1, android.view.animation.Interpolator p2, android.os.CancellationSignal p3, android.view.WindowInsetsAnimationControlListener p4);
    int getSystemBarsAppearance();
    int getSystemBarsBehavior();
    void hide(int p0);
    void removeOnControllableInsetsChangedListener(android.view.WindowInsetsController.OnControllableInsetsChangedListener p0);
    void setSystemBarsAppearance(int p0, int p1);
    void setSystemBarsBehavior(int p0);
    void show(int p0);

    public static interface OnControllableInsetsChangedListener {
    }
}
