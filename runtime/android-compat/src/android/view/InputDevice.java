// SPDX-License-Identifier: GPL-3.0-or-later
// Generated from the calls AndroidX and Compose make (headless: nothing is drawn); see docs/runtime/compose.md.
package android.view;

public class InputDevice {
    public static android.view.InputDevice getDevice(int p0) { return new android.view.InputDevice(); }
    public int getKeyboardType() { return 0; }
    public android.view.InputDevice.MotionRange getMotionRange(int p0) { return null; }
    public android.view.InputDevice.MotionRange getMotionRange(int p0, int p1) { return null; }
    public int getSources() { return 0; }
    public boolean isVirtual() { return false; }
    public boolean supportsSource(int p0) { return false; }
    public InputDevice() {}

    public static class MotionRange {
        public float getRange() { return 0f; }
        public boolean isFromSource(int p0) { return false; }
        public MotionRange() {}
    }
}
