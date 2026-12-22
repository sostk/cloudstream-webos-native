// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

public class BadParcelableException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public BadParcelableException(String msg) {
        super(msg);
    }

    public BadParcelableException(Exception cause) {
        super(cause);
    }
}
