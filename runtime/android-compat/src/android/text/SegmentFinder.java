// SPDX-License-Identifier: GPL-3.0-or-later
// Signatures follow the Android SDK (android.text.SegmentFinder).
package android.text;

public abstract class SegmentFinder {
    public static final int DONE = -1;

    public abstract int previousStartBoundary(int offset);

    public abstract int previousEndBoundary(int offset);

    public abstract int nextStartBoundary(int offset);

    public abstract int nextEndBoundary(int offset);
}
