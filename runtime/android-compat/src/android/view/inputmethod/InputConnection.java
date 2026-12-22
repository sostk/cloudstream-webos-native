// SPDX-License-Identifier: GPL-3.0-or-later
// Generated from the calls AndroidX and Compose make (headless: nothing is drawn); see docs/runtime/compose.md.
package android.view.inputmethod;

public interface InputConnection {
    boolean beginBatchEdit();
    boolean clearMetaKeyStates(int p0);
    void closeConnection();
    boolean commitCompletion(android.view.inputmethod.CompletionInfo p0);
    boolean commitContent(android.view.inputmethod.InputContentInfo p0, int p1, android.os.Bundle p2);
    boolean commitCorrection(android.view.inputmethod.CorrectionInfo p0);
    boolean commitText(java.lang.CharSequence p0, int p1);
    boolean deleteSurroundingText(int p0, int p1);
    boolean deleteSurroundingTextInCodePoints(int p0, int p1);
    boolean endBatchEdit();
    boolean finishComposingText();
    int getCursorCapsMode(int p0);
    android.view.inputmethod.ExtractedText getExtractedText(android.view.inputmethod.ExtractedTextRequest p0, int p1);
    android.os.Handler getHandler();
    java.lang.CharSequence getSelectedText(int p0);
    java.lang.CharSequence getTextAfterCursor(int p0, int p1);
    java.lang.CharSequence getTextBeforeCursor(int p0, int p1);
    boolean performContextMenuAction(int p0);
    boolean performEditorAction(int p0);
    void performHandwritingGesture(android.view.inputmethod.HandwritingGesture p0, java.util.concurrent.Executor p1, java.util.function.IntConsumer p2);
    boolean performPrivateCommand(java.lang.String p0, android.os.Bundle p1);
    boolean previewHandwritingGesture(android.view.inputmethod.PreviewableHandwritingGesture p0, android.os.CancellationSignal p1);
    boolean reportFullscreenMode(boolean p0);
    boolean requestCursorUpdates(int p0);
    boolean sendKeyEvent(android.view.KeyEvent p0);
    boolean setComposingRegion(int p0, int p1);
    boolean setComposingText(java.lang.CharSequence p0, int p1);
    boolean setSelection(int p0, int p1);
}
