// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

public interface TextDirectionHeuristic {
    boolean isRtl(char[] array, int start, int count);

    boolean isRtl(CharSequence cs, int start, int count);
}
