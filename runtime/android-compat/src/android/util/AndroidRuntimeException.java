// SPDX-License-Identifier: GPL-3.0-or-later
package android.util;

public class AndroidRuntimeException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public AndroidRuntimeException() {}

    public AndroidRuntimeException(String name) {
        super(name);
    }

    public AndroidRuntimeException(String name, Throwable cause) {
        super(name, cause);
    }

    public AndroidRuntimeException(Exception cause) {
        super(cause);
    }
}
