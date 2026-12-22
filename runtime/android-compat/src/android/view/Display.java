// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

/** The TV plane as a display: 1920x1080 px at 60 Hz, the metrics of DisplayMetrics.setToDefaults. */
public class Display {
    public static final int DEFAULT_DISPLAY = 0;
    private static final Display DEFAULT = new Display();

    public static class Mode {
        public int getModeId() { return 1; }
        public int getPhysicalWidth() { return 1920; }
        public int getPhysicalHeight() { return 1080; }
        public float getRefreshRate() { return 60f; }
    }

    private static final Mode MODE = new Mode();

    Display() {}

    /** The runtime's one display. */
    public static Display csweb() {
        return DEFAULT;
    }

    public int getDisplayId() { return DEFAULT_DISPLAY; }
    public String getName() { return "Built-in Screen"; }
    public int getRotation() { return Surface.ROTATION_0; }
    public float getRefreshRate() { return 60f; }
    public Mode getMode() { return MODE; }
    public Mode[] getSupportedModes() { return new Mode[] {MODE}; }
    public boolean isValid() { return true; }
    public int getState() { return 2; }

    public void getMetrics(android.util.DisplayMetrics outMetrics) {
        outMetrics.setToDefaults();
    }

    public void getRealMetrics(android.util.DisplayMetrics outMetrics) {
        outMetrics.setToDefaults();
    }

    public void getSize(android.graphics.Point outSize) {
        android.util.DisplayMetrics m = new android.util.DisplayMetrics();
        m.setToDefaults();
        outSize.set(m.widthPixels, m.heightPixels);
    }

    public void getRealSize(android.graphics.Point outSize) {
        getSize(outSize);
    }

    public int getWidth() {
        android.graphics.Point p = new android.graphics.Point();
        getSize(p);
        return p.x;
    }

    public int getHeight() {
        android.graphics.Point p = new android.graphics.Point();
        getSize(p);
        return p.y;
    }
}
