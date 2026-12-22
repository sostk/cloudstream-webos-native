// SPDX-License-Identifier: GPL-3.0-or-later
// Type only: there are no action modes (text selection toolbars) in the runtime; View.startActionMode
// returns null, as Android does when no mode can start.
package android.view;

public abstract class ActionMode {
    public static final int TYPE_PRIMARY = 0, TYPE_FLOATING = 1;

    public interface Callback {
        boolean onCreateActionMode(ActionMode mode, Menu menu);

        boolean onPrepareActionMode(ActionMode mode, Menu menu);

        boolean onActionItemClicked(ActionMode mode, MenuItem item);

        void onDestroyActionMode(ActionMode mode);
    }

    public abstract static class Callback2 implements Callback {
        public void onGetContentRect(ActionMode mode, View view, android.graphics.Rect outRect) {
            if (view != null) outRect.set(0, 0, view.getWidth(), view.getHeight());
        }
    }

    public abstract void finish();

    public abstract void invalidate();

    public void invalidateContentRect() {}

    public int getType() { return TYPE_PRIMARY; }
}
