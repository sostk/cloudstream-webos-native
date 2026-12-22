// SPDX-License-Identifier: GPL-3.0-or-later
// Generated from the calls AndroidX and Compose make (headless: nothing is drawn); see docs/runtime/compose.md.
package android.view.inputmethod;

public class EditorInfo {
    public android.os.Bundle extras;
    public android.os.LocaleList hintLocales;
    public int imeOptions;
    public int initialSelEnd;
    public int initialSelStart;
    public int inputType;
    public java.lang.String privateImeOptions;
    public java.lang.CharSequence getInitialSelectedText(int p0) { return null; }
    public java.lang.CharSequence getInitialTextAfterCursor(int p0, int p1) { return null; }
    public java.lang.CharSequence getInitialTextBeforeCursor(int p0, int p1) { return null; }
    public boolean isStylusHandwritingEnabled() { return false; }
    public void setInitialSurroundingSubText(java.lang.CharSequence p0, int p1) {}
    public void setStylusHandwritingEnabled(boolean p0) {}
    public void setSupportedHandwritingGesturePreviews(java.util.Set<java.lang.Class<? extends android.view.inputmethod.PreviewableHandwritingGesture>> p0) {}
    public void setSupportedHandwritingGestures(java.util.List<java.lang.Class<? extends android.view.inputmethod.HandwritingGesture>> p0) {}
    public EditorInfo() {}
}
