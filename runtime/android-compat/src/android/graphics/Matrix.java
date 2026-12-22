// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

/** Android's 3x3 matrix, as far as Compose uses it: values, translation, identity and mapping rectangles. */
public class Matrix {
    public static final int MSCALE_X = 0, MSKEW_X = 1, MTRANS_X = 2, MSKEW_Y = 3, MSCALE_Y = 4, MTRANS_Y = 5,
            MPERSP_0 = 6, MPERSP_1 = 7, MPERSP_2 = 8;
    private final float[] v = new float[9];

    public Matrix() {
        reset();
    }

    public Matrix(Matrix src) {
        set(src);
    }

    public void reset() {
        java.util.Arrays.fill(v, 0);
        v[MSCALE_X] = v[MSCALE_Y] = v[MPERSP_2] = 1;
    }

    public void set(Matrix src) {
        if (src == null) reset();
        else System.arraycopy(src.v, 0, v, 0, 9);
    }

    public boolean isIdentity() {
        return v[0] == 1 && v[1] == 0 && v[2] == 0 && v[3] == 0 && v[4] == 1 && v[5] == 0 && v[6] == 0 && v[7] == 0 && v[8] == 1;
    }

    public void getValues(float[] values) {
        System.arraycopy(v, 0, values, 0, 9);
    }

    public void setValues(float[] values) {
        System.arraycopy(values, 0, v, 0, 9);
    }

    public void setTranslate(float dx, float dy) {
        reset();
        v[MTRANS_X] = dx;
        v[MTRANS_Y] = dy;
    }

    public void setScale(float sx, float sy) {
        reset();
        v[MSCALE_X] = sx;
        v[MSCALE_Y] = sy;
    }

    private static float[] multiply(float[] a, float[] b) {
        float[] r = new float[9];
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                r[i * 3 + j] = a[i * 3] * b[j] + a[i * 3 + 1] * b[3 + j] + a[i * 3 + 2] * b[6 + j];
            }
        }
        return r;
    }

    /** this = this x other. */
    public boolean preConcat(Matrix other) {
        System.arraycopy(multiply(v, other.v), 0, v, 0, 9);
        return true;
    }

    /** this = other x this. */
    public boolean postConcat(Matrix other) {
        System.arraycopy(multiply(other.v, v), 0, v, 0, 9);
        return true;
    }

    public boolean setConcat(Matrix a, Matrix b) {
        System.arraycopy(multiply(a.v, b.v), 0, v, 0, 9);
        return true;
    }

    public boolean preScale(float sx, float sy) {
        Matrix s = new Matrix();
        s.setScale(sx, sy);
        return preConcat(s);
    }

    public boolean postScale(float sx, float sy) {
        Matrix s = new Matrix();
        s.setScale(sx, sy);
        return postConcat(s);
    }

    public boolean invert(Matrix inverse) {
        float a = v[0], b = v[1], c = v[2], d = v[3], e = v[4], f = v[5], g = v[6], h = v[7], i = v[8];
        float det = a * (e * i - f * h) - b * (d * i - f * g) + c * (d * h - e * g);
        if (det == 0 || Float.isNaN(det)) return false;
        if (inverse == null) return true;
        float[] r = {
            (e * i - f * h) / det, (c * h - b * i) / det, (b * f - c * e) / det,
            (f * g - d * i) / det, (a * i - c * g) / det, (c * d - a * f) / det,
            (d * h - e * g) / det, (b * g - a * h) / det, (a * e - b * d) / det};
        System.arraycopy(r, 0, inverse.v, 0, 9);
        return true;
    }

    public void mapPoints(float[] pts) {
        for (int k = 0; k + 1 < pts.length; k += 2) {
            float x = pts[k], y = pts[k + 1];
            float w = v[6] * x + v[7] * y + v[8];
            if (w == 0) w = 1;
            pts[k] = (v[0] * x + v[1] * y + v[2]) / w;
            pts[k + 1] = (v[3] * x + v[4] * y + v[5]) / w;
        }
    }

    public boolean preTranslate(float dx, float dy) {
        v[MTRANS_X] += v[MSCALE_X] * dx + v[MSKEW_X] * dy;
        v[MTRANS_Y] += v[MSKEW_Y] * dx + v[MSCALE_Y] * dy;
        return true;
    }

    public boolean postTranslate(float dx, float dy) {
        v[MTRANS_X] += dx * v[MPERSP_2];
        v[MTRANS_Y] += dy * v[MPERSP_2];
        v[MSCALE_X] += dx * v[MPERSP_0]; v[MSKEW_X] += dx * v[MPERSP_1];
        v[MSKEW_Y] += dy * v[MPERSP_0]; v[MSCALE_Y] += dy * v[MPERSP_1];
        return true;
    }

    /** Maps the rectangle's corners and keeps their bounds, as Android's (true when it stays a rectangle). */
    public boolean mapRect(RectF r) {
        float[] xs = {r.left, r.right, r.right, r.left}, ys = {r.top, r.top, r.bottom, r.bottom};
        float l = Float.MAX_VALUE, t = Float.MAX_VALUE, rt = -Float.MAX_VALUE, b = -Float.MAX_VALUE;
        for (int i = 0; i < 4; i++) {
            float w = v[6] * xs[i] + v[7] * ys[i] + v[8];
            if (w == 0) w = 1;
            float x = (v[0] * xs[i] + v[1] * ys[i] + v[2]) / w, y = (v[3] * xs[i] + v[4] * ys[i] + v[5]) / w;
            l = Math.min(l, x); rt = Math.max(rt, x); t = Math.min(t, y); b = Math.max(b, y);
        }
        r.set(l, t, rt, b);
        return v[1] == 0 && v[3] == 0 && v[6] == 0 && v[7] == 0;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Matrix && java.util.Arrays.equals(v, ((Matrix) o).v);
    }

    @Override
    public int hashCode() {
        return java.util.Arrays.hashCode(v);
    }
}
