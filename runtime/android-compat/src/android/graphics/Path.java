// SPDX-License-Identifier: GPL-3.0-or-later
// Generated from the calls AndroidX and Compose make (headless: nothing is drawn); see docs/runtime/compose.md.
package android.graphics;

public class Path {
    public Path() {}
    public void addArc(android.graphics.RectF p0, float p1, float p2) {}
    public void addOval(android.graphics.RectF p0, android.graphics.Path.Direction p1) {}
    public void addPath(android.graphics.Path p0, float p1, float p2) {}
    public void addRect(android.graphics.RectF p0, android.graphics.Path.Direction p1) {}
    public void addRect(float left, float top, float right, float bottom, android.graphics.Path.Direction dir) {}
    public void addRoundRect(android.graphics.RectF p0, float[] p1, android.graphics.Path.Direction p2) {}
    public void arcTo(android.graphics.RectF p0, float p1, float p2, boolean p3) {}
    public void close() {}
    public void computeBounds(android.graphics.RectF p0, boolean p1) {}
    public void cubicTo(float p0, float p1, float p2, float p3, float p4, float p5) {}
    private android.graphics.Path.FillType fillType = android.graphics.Path.FillType.WINDING;
    public android.graphics.Path.FillType getFillType() { return fillType; }
    public boolean isConvex() { return false; }
    public boolean isEmpty() { return false; }
    public void lineTo(float p0, float p1) {}
    public void moveTo(float p0, float p1) {}
    public void offset(float p0, float p1) {}
    public boolean op(android.graphics.Path p0, android.graphics.Path p1, android.graphics.Path.Op p2) { return false; }
    public void quadTo(float p0, float p1, float p2, float p3) {}
    public void rCubicTo(float p0, float p1, float p2, float p3, float p4, float p5) {}
    public void rLineTo(float p0, float p1) {}
    public void rMoveTo(float p0, float p1) {}
    public void rQuadTo(float p0, float p1, float p2, float p3) {}
    public void reset() {}
    public void rewind() {}
    public void setFillType(android.graphics.Path.FillType p0) { fillType = p0; }
    public void transform(android.graphics.Matrix p0) {}

    public static enum Direction {
        CCW, CW;
    }

    public static enum FillType {
        EVEN_ODD, WINDING;
    }

    public static enum Op {
        DIFFERENCE, INTERSECT, REVERSE_DIFFERENCE, UNION, XOR;
    }
}
