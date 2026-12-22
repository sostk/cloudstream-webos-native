// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.inputmethod;

/** Android's InputConnectionWrapper: forwards to the connection it wraps. */
public class InputConnectionWrapper implements InputConnection {
    private InputConnection target;
    private final boolean mutable;

    public InputConnectionWrapper(InputConnection target, boolean mutable) {
        this.target = target;
        this.mutable = mutable;
    }

    public void setTarget(InputConnection target) {
        if (this.target != null && !mutable) throw new SecurityException("not mutable");
        this.target = target;
    }

    @Override public boolean beginBatchEdit() { return target.beginBatchEdit(); }
    @Override public boolean clearMetaKeyStates(int p0) { return target.clearMetaKeyStates(p0); }
    @Override public void closeConnection() { target.closeConnection(); }
    @Override public boolean commitCompletion(android.view.inputmethod.CompletionInfo p0) { return target.commitCompletion(p0); }
    @Override public boolean commitContent(android.view.inputmethod.InputContentInfo p0, int p1, android.os.Bundle p2) { return target.commitContent(p0, p1, p2); }
    @Override public boolean commitCorrection(android.view.inputmethod.CorrectionInfo p0) { return target.commitCorrection(p0); }
    @Override public boolean commitText(java.lang.CharSequence p0, int p1) { return target.commitText(p0, p1); }
    @Override public boolean deleteSurroundingText(int p0, int p1) { return target.deleteSurroundingText(p0, p1); }
    @Override public boolean deleteSurroundingTextInCodePoints(int p0, int p1) { return target.deleteSurroundingTextInCodePoints(p0, p1); }
    @Override public boolean endBatchEdit() { return target.endBatchEdit(); }
    @Override public boolean finishComposingText() { return target.finishComposingText(); }
    @Override public int getCursorCapsMode(int p0) { return target.getCursorCapsMode(p0); }
    @Override public android.view.inputmethod.ExtractedText getExtractedText(android.view.inputmethod.ExtractedTextRequest p0, int p1) { return target.getExtractedText(p0, p1); }
    @Override public android.os.Handler getHandler() { return target.getHandler(); }
    @Override public java.lang.CharSequence getSelectedText(int p0) { return target.getSelectedText(p0); }
    @Override public java.lang.CharSequence getTextAfterCursor(int p0, int p1) { return target.getTextAfterCursor(p0, p1); }
    @Override public java.lang.CharSequence getTextBeforeCursor(int p0, int p1) { return target.getTextBeforeCursor(p0, p1); }
    @Override public boolean performContextMenuAction(int p0) { return target.performContextMenuAction(p0); }
    @Override public boolean performEditorAction(int p0) { return target.performEditorAction(p0); }
    @Override public void performHandwritingGesture(android.view.inputmethod.HandwritingGesture p0, java.util.concurrent.Executor p1, java.util.function.IntConsumer p2) { target.performHandwritingGesture(p0, p1, p2); }
    @Override public boolean performPrivateCommand(java.lang.String p0, android.os.Bundle p1) { return target.performPrivateCommand(p0, p1); }
    @Override public boolean previewHandwritingGesture(android.view.inputmethod.PreviewableHandwritingGesture p0, android.os.CancellationSignal p1) { return target.previewHandwritingGesture(p0, p1); }
    @Override public boolean reportFullscreenMode(boolean p0) { return target.reportFullscreenMode(p0); }
    @Override public boolean requestCursorUpdates(int p0) { return target.requestCursorUpdates(p0); }
    @Override public boolean sendKeyEvent(android.view.KeyEvent p0) { return target.sendKeyEvent(p0); }
    @Override public boolean setComposingRegion(int p0, int p1) { return target.setComposingRegion(p0, p1); }
    @Override public boolean setComposingText(java.lang.CharSequence p0, int p1) { return target.setComposingText(p0, p1); }
    @Override public boolean setSelection(int p0, int p1) { return target.setSelection(p0, p1); }
}
