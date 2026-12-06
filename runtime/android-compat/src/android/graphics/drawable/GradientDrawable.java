// SPDX-License-Identifier: GPL-3.0-or-later
// A shape drawable plugins build in code for their settings screens (rounded cards, dots). Kept and
// never drawn, like every Drawable here: the native app styles dialogs itself.
package android.graphics.drawable;

public class GradientDrawable extends Drawable {
    public static final int RECTANGLE = 0, OVAL = 1, LINE = 2, RING = 3;
    public static final int LINEAR_GRADIENT = 0, RADIAL_GRADIENT = 1, SWEEP_GRADIENT = 2;

    public enum Orientation { TOP_BOTTOM, TR_BL, RIGHT_LEFT, BR_TL, BOTTOM_TOP, BL_TR, LEFT_RIGHT, TL_BR }

    private int shape = RECTANGLE;
    private int color;
    private int[] colors;
    private float cornerRadius;
    private float[] cornerRadii;
    private int strokeWidth, strokeColor;
    private Orientation orientation = Orientation.TOP_BOTTOM;
    private int gradientType = LINEAR_GRADIENT;
    private int width = -1, height = -1;

    public GradientDrawable() {}

    public GradientDrawable(Orientation orientation, int[] colors) {
        this.orientation = orientation;
        this.colors = colors;
    }

    public void setShape(int shape) { this.shape = shape; }
    public int getShape() { return shape; }
    public void setColor(int argb) { color = argb; colors = null; }
    public void setColors(int[] colors) { this.colors = colors; }
    public void setColors(int[] colors, float[] offsets) { this.colors = colors; }
    public int[] getColors() { return colors; }
    public void setCornerRadius(float radius) { cornerRadius = radius; cornerRadii = null; }
    public float getCornerRadius() { return cornerRadius; }
    public void setCornerRadii(float[] radii) { cornerRadii = radii; }
    public float[] getCornerRadii() { return cornerRadii; }
    public void setStroke(int width, int color) { strokeWidth = width; strokeColor = color; }
    public void setStroke(int width, int color, float dashWidth, float dashGap) { setStroke(width, color); }
    public void setOrientation(Orientation orientation) { this.orientation = orientation; }
    public Orientation getOrientation() { return orientation; }
    public void setGradientType(int type) { gradientType = type; }
    public int getGradientType() { return gradientType; }
    public void setGradientRadius(float radius) {}
    public void setGradientCenter(float x, float y) {}
    public void setSize(int width, int height) { this.width = width; this.height = height; }
    public void setAlpha(int alpha) {}
    public int getIntrinsicWidth() { return width; }
    public int getIntrinsicHeight() { return height; }
}
