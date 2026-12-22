// SPDX-License-Identifier: GPL-3.0-or-later
package android.util;

/** Android's base for checked framework exceptions (Settings.SettingNotFoundException). */
public class AndroidException extends Exception {
    private static final long serialVersionUID = 1L;

    public AndroidException() {}

    public AndroidException(String name) { super(name); }

    public AndroidException(String name, Throwable cause) { super(name, cause); }

    public AndroidException(Exception cause) { super(cause); }
}
