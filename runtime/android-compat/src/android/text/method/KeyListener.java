// SPDX-License-Identifier: GPL-3.0-or-later
// Signatures follow the Android SDK (android.text.method.KeyListener).
package android.text.method;

public interface KeyListener {
    int getInputType();

    boolean onKeyDown(android.view.View view, android.text.Editable text, int keyCode, android.view.KeyEvent event);

    boolean onKeyUp(android.view.View view, android.text.Editable text, int keyCode, android.view.KeyEvent event);

    boolean onKeyOther(android.view.View view, android.text.Editable text, android.view.KeyEvent event);

    void clearMetaKeyState(android.view.View view, android.text.Editable content, int states);
}
