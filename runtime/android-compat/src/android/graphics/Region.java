// SPDX-License-Identifier: GPL-3.0-or-later
// Generated from the calls AndroidX and Compose make (headless: nothing is drawn); see docs/runtime/compose.md.
package android.graphics;

public class Region {
    public Region() {}
    public Region(android.graphics.Rect p0) {}
    public android.graphics.Rect getBounds() { return new android.graphics.Rect(); }
    public boolean isEmpty() { return false; }
    public boolean op(int p0, int p1, int p2, int p3, android.graphics.Region.Op p4) { return false; }
    public boolean op(android.graphics.Region p0, android.graphics.Region.Op p1) { return false; }
    public boolean set(int p0, int p1, int p2, int p3) { return false; }
    public boolean setPath(android.graphics.Path p0, android.graphics.Region p1) { return false; }

    public static enum Op {
        DIFFERENCE, INTERSECT;
    }
}
