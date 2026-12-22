// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

/** A span that is not copied with its text (Android's marker interface). */
public interface NoCopySpan {
    class Concrete implements NoCopySpan {}
}
