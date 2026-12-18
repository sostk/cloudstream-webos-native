// SPDX-License-Identifier: GPL-3.0-or-later
// The on-screen keyboard is the native app's: its text field opens the TV's keyboard when the user
// picks it, so a plugin's request to show one is not taken (false, as Android answers when it cannot).
package android.view.inputmethod;

import android.view.View;

public final class InputMethodManager {
    public static final int SHOW_IMPLICIT = 1, SHOW_FORCED = 2, HIDE_IMPLICIT_ONLY = 1, HIDE_NOT_ALWAYS = 2;
    private static final InputMethodManager INSTANCE = new InputMethodManager();

    private InputMethodManager() {}

    public static InputMethodManager csweb() {
        return INSTANCE;
    }

    public boolean showSoftInput(View view, int flags) {
        return false;
    }

    public boolean isActive() {
        return false;
    }

    public boolean isActive(View view) {
        return false;
    }
}
