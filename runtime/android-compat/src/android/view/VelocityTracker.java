// SPDX-License-Identifier: GPL-3.0-or-later
// Generated from the calls AndroidX and Compose make (headless: nothing is drawn); see docs/runtime/compose.md.
package android.view;

public class VelocityTracker {
    public void addMovement(android.view.MotionEvent p0) {}
    public void clear() {}
    public void computeCurrentVelocity(int p0) {}
    public void computeCurrentVelocity(int p0, float p1) {}
    public float getAxisVelocity(int p0) { return 0f; }
    public float getAxisVelocity(int p0, int p1) { return 0f; }
    public float getXVelocity() { return 0f; }
    public float getXVelocity(int p0) { return 0f; }
    public float getYVelocity() { return 0f; }
    public float getYVelocity(int p0) { return 0f; }
    public boolean isAxisSupported(int p0) { return false; }
    public static android.view.VelocityTracker obtain() { return new android.view.VelocityTracker(); }
    public void recycle() {}
    public VelocityTracker() {}
}
