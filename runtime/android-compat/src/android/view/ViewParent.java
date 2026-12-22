// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

/** Android's ViewParent. The calls a parent passes on reach the view root (ViewRootImpl), which ends them. */
public interface ViewParent {
    ViewParent getParent();

    void requestChildFocus(View child, View focused);

    void requestLayout();

    boolean isLayoutRequested();

    void clearChildFocus(View child);

    View focusSearch(View v, int direction);

    default View keyboardNavigationClusterSearch(View currentCluster, int direction) {
        ViewParent p = getParent();
        return p != null ? p.keyboardNavigationClusterSearch(currentCluster, direction) : null;
    }

    default void invalidateChild(View child, android.graphics.Rect r) {
        ViewParent p = getParent();
        if (p != null) p.invalidateChild(child, r);
    }

    default ViewParent invalidateChildInParent(int[] location, android.graphics.Rect r) {
        return getParent();
    }

    default void onDescendantInvalidated(View child, View target) {
        ViewParent p = getParent();
        if (p != null) p.onDescendantInvalidated(this instanceof View ? (View) this : child, target);
    }

    default void requestDisallowInterceptTouchEvent(boolean disallowIntercept) {
        ViewParent p = getParent();
        if (p != null) p.requestDisallowInterceptTouchEvent(disallowIntercept);
    }

    default boolean requestChildRectangleOnScreen(View child, android.graphics.Rect rectangle, boolean immediate) {
        return false;
    }

    default boolean requestSendAccessibilityEvent(View child, android.view.accessibility.AccessibilityEvent event) {
        return false;
    }

    default void requestTransparentRegion(View child) {}

    default void focusableViewAvailable(View v) {}

    default void bringChildToFront(View child) {}

    default void recomputeViewAttributes(View child) {}

    default boolean showContextMenuForChild(View originalView) { return false; }

    default ActionMode startActionModeForChild(View originalView, ActionMode.Callback callback) { return null; }

    default ActionMode startActionModeForChild(View originalView, ActionMode.Callback callback, int type) { return null; }

    default void createContextMenu(ContextMenu menu) {}

    default void childDrawableStateChanged(View child) {}

    default void childHasTransientStateChanged(View child, boolean hasTransientState) {}

    default void notifySubtreeAccessibilityStateChanged(View child, View source, int changeType) {}

    default boolean canResolveLayoutDirection() { return true; }
    default boolean isLayoutDirectionResolved() { return true; }
    default int getLayoutDirection() { return View.LAYOUT_DIRECTION_LTR; }
    default boolean canResolveTextDirection() { return true; }
    default boolean isTextDirectionResolved() { return true; }
    default int getTextDirection() { return 1; }
    default boolean canResolveTextAlignment() { return true; }
    default boolean isTextAlignmentResolved() { return true; }
    default int getTextAlignment() { return 1; }
    default ViewParent getParentForAccessibility() { return getParent(); }

    default boolean onStartNestedScroll(View child, View target, int nestedScrollAxes) { return false; }
    default void onNestedScrollAccepted(View child, View target, int nestedScrollAxes) {}
    default void onStopNestedScroll(View target) {}
    default void onNestedScroll(View target, int dxConsumed, int dyConsumed, int dxUnconsumed, int dyUnconsumed) {}
    default void onNestedPreScroll(View target, int dx, int dy, int[] consumed) {}
    default boolean onNestedFling(View target, float velocityX, float velocityY, boolean consumed) { return false; }
    default boolean onNestedPreFling(View target, float velocityX, float velocityY) { return false; }
    default boolean onNestedPrePerformAccessibilityAction(View target, int action, android.os.Bundle arguments) { return false; }
}
