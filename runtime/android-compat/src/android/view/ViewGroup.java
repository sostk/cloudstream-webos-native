// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.content.Context;
import android.util.AttributeSet;

import java.util.ArrayList;
import java.util.List;

public abstract class ViewGroup extends View implements ViewParent {
    private boolean addStatesFromChildren;

    public void setAddStatesFromChildren(boolean addsStates) {
        addStatesFromChildren = addsStates;
        refreshDrawableState();
    }

    public boolean addStatesFromChildren() {
        return addStatesFromChildren;
    }

    boolean isAddStatesFromChildren() {
        return addStatesFromChildren;
    }

    public void childDrawableStateChanged(View child) {
        if (addStatesFromChildren) refreshDrawableState();
    }

    /** As Android's: with addStatesFromChildren, the children's states are added to this group's. */
    @Override
    protected int[] onCreateDrawableState(int extraSpace) {
        if (!addStatesFromChildren) return super.onCreateDrawableState(extraSpace);
        int need = 0;
        for (int i = 0; i < getChildCount(); i++) need += getChildAt(i).getDrawableState().length;
        int[] state = super.onCreateDrawableState(extraSpace + need);
        for (int i = 0; i < getChildCount(); i++) state = mergeDrawableStates(state, getChildAt(i).getDrawableState());
        return state;
    }

    @Override
    public int getBaseline() {
        return -1;
    }

    public void removeViewsInLayout(int start, int count) {
        for (int i = start + count - 1; i >= start; i--) removeViewInLayout(getChildAt(i));
    }
    public static class LayoutParams {
        public static final int MATCH_PARENT = -1;
        @Deprecated public static final int FILL_PARENT = -1;
        public static final int WRAP_CONTENT = -2;
        public int width;
        public int height;

        public LayoutParams(int width, int height) {
            this.width = width;
            this.height = height;
        }

        public LayoutParams(LayoutParams source) {
            this(source.width, source.height);
        }

        /** As Android's: a subclass resolves its start and end margins for the direction. */
        public void resolveLayoutDirection(int layoutDirection) {}

        static final int[] SIZE = {0x010100f4, 0x010100f5};  // android:layout_width, layout_height

        /** As Android's: layout_width and layout_height from XML (WRAP_CONTENT where one is missing). */
        public LayoutParams(Context c, AttributeSet attrs) {
            android.content.res.TypedArray a = c.obtainStyledAttributes(attrs, SIZE);
            width = a.getLayoutDimension(0, WRAP_CONTENT);
            height = a.getLayoutDimension(1, WRAP_CONTENT);
            a.recycle();
        }
    }

    public static class MarginLayoutParams extends LayoutParams {
        public int leftMargin, topMargin, rightMargin, bottomMargin;

        public MarginLayoutParams(int width, int height) {
            super(width, height);
        }

        public MarginLayoutParams(MarginLayoutParams source) {
            this((LayoutParams) source);
        }

        private int layoutDirection = View.LAYOUT_DIRECTION_LTR;

        public void setLayoutDirection(int layoutDirection) {
            if (layoutDirection == View.LAYOUT_DIRECTION_LTR || layoutDirection == View.LAYOUT_DIRECTION_RTL) this.layoutDirection = layoutDirection;
        }

        public int getLayoutDirection() {
            return layoutDirection;
        }

        public boolean isMarginRelative() {
            return false;
        }

        public void resolveLayoutDirection(int layoutDirection) {
            setLayoutDirection(layoutDirection);
        }

        public MarginLayoutParams(LayoutParams source) {
            super(source);
            if (source instanceof MarginLayoutParams) {
                MarginLayoutParams m = (MarginLayoutParams) source;
                setMargins(m.leftMargin, m.topMargin, m.rightMargin, m.bottomMargin);
            }
        }

        // android:layout_margin, layout_marginLeft, Top, Right, Bottom, Start, End, Horizontal, Vertical
        private static final int[] MARGINS = {0x010100f6, 0x010100f7, 0x010100f8, 0x010100f9, 0x010100fa,
                0x010103b5, 0x010103b6, 0x0101053b, 0x0101053c};

        public MarginLayoutParams(Context c, AttributeSet attrs) {
            super(c, attrs);
            android.content.res.TypedArray a = c.obtainStyledAttributes(attrs, MARGINS);
            int all = a.getDimensionPixelSize(0, -1);
            if (all >= 0) {
                setMargins(all, all, all, all);
            } else {
                int h = a.getDimensionPixelSize(7, -1), v = a.getDimensionPixelSize(8, -1);
                leftMargin = a.getDimensionPixelSize(5, a.getDimensionPixelSize(1, h >= 0 ? h : 0));
                rightMargin = a.getDimensionPixelSize(6, a.getDimensionPixelSize(3, h >= 0 ? h : 0));
                topMargin = a.getDimensionPixelSize(2, v >= 0 ? v : 0);
                bottomMargin = a.getDimensionPixelSize(4, v >= 0 ? v : 0);
            }
            a.recycle();
        }

        public void setMargins(int left, int top, int right, int bottom) {
            leftMargin = left;
            topMargin = top;
            rightMargin = right;
            bottomMargin = bottom;
        }

        public void setMarginStart(int start) {
            leftMargin = start;
        }

        public void setMarginEnd(int end) {
            rightMargin = end;
        }

        public int getMarginStart() {
            return leftMargin;
        }

        public int getMarginEnd() {
            return rightMargin;
        }
    }


    public interface OnHierarchyChangeListener {
        void onChildViewAdded(View parent, View child);

        void onChildViewRemoved(View parent, View child);
    }

    private final List<View> children = new ArrayList<>();

    public static final int FOCUS_BEFORE_DESCENDANTS = 0x20000, FOCUS_AFTER_DESCENDANTS = 0x40000,
            FOCUS_BLOCK_DESCENDANTS = 0x60000;
    public static final int LAYOUT_MODE_CLIP_BOUNDS = 0, LAYOUT_MODE_OPTICAL_BOUNDS = 1;
    private int descendantFocusability = FOCUS_BEFORE_DESCENDANTS;
    private View focusedChild;
    private OnHierarchyChangeListener hierarchyListener;
    private int layoutMode = LAYOUT_MODE_CLIP_BOUNDS;
    private boolean clipChildren = true, clipToPadding = true, transitionGroup, splitMotionEvents = true;

    public void setDescendantFocusability(int focusability) {
        descendantFocusability = focusability;
    }

    public int getDescendantFocusability() {
        return descendantFocusability;
    }

    public ViewGroup(Context context) {
        super(context);
    }

    public ViewGroup(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public ViewGroup(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public ViewGroup(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
    }

    // ---- children --------------------------------------------------------------------------------

    public void addView(View child) {
        addView(child, -1);
    }

    public void addView(View child, int index) {
        if (child == null) throw new IllegalArgumentException("Cannot add a null child view to a ViewGroup");
        LayoutParams params = child.getLayoutParams();
        if (params == null) params = generateDefaultLayoutParams();
        addView(child, index, params);
    }

    public void addView(View child, LayoutParams params) {
        addView(child, -1, params);
    }

    public void addView(View child, int width, int height) {
        LayoutParams params = generateDefaultLayoutParams();
        params.width = width;
        params.height = height;
        addView(child, -1, params);
    }

    /** As Android's: lays out again and attaches the child when this group is attached. */
    public void addView(View child, int index, LayoutParams params) {
        if (child == null) throw new IllegalArgumentException("Cannot add a null child view to a ViewGroup");
        requestLayout();
        invalidate();
        addViewInner(child, index, params, false);
    }

    protected boolean addViewInLayout(View child, int index, LayoutParams params) {
        return addViewInLayout(child, index, params, false);
    }

    protected boolean addViewInLayout(View child, int index, LayoutParams params, boolean preventRequestLayout) {
        if (child == null) throw new IllegalArgumentException("Cannot add a null child view to a ViewGroup");
        addViewInner(child, index, params, preventRequestLayout);
        return true;
    }

    private void addViewInner(View child, int index, LayoutParams params, boolean preventRequestLayout) {
        if (child.getParent() != null) {
            throw new IllegalStateException("The specified child already has a parent. You must call removeView() on the child's parent first.");
        }
        if (params == null) params = generateDefaultLayoutParams();
        if (!checkLayoutParams(params)) params = generateLayoutParams(params);
        if (preventRequestLayout) child.setLayoutParamsSilently(params);
        else child.setLayoutParams(params);
        if (index < 0) children.add(child); else children.add(index, child);
        child.assignParent(this);
        if (attachInfo != null) child.dispatchAttachedToWindow(attachInfo, getVisibility());
        if (hierarchyListener != null) hierarchyListener.onChildViewAdded(this, child);
        onViewAdded(child);
    }

    public void onViewAdded(View child) {}

    public void onViewRemoved(View child) {}

    public void setOnHierarchyChangeListener(OnHierarchyChangeListener listener) {
        hierarchyListener = listener;
    }

    public void removeView(View view) {
        int i = children.indexOf(view);
        if (i >= 0) removeViewAt(i);
    }

    public void removeViewAt(int index) {
        removeViewInternal(index);
        requestLayout();
        invalidate();
    }

    public void removeViewInLayout(View view) {
        int i = children.indexOf(view);
        if (i >= 0) removeViewInternal(i);
    }

    public void removeViews(int start, int count) {
        for (int i = start + count - 1; i >= start; i--) removeViewInternal(i);
        requestLayout();
        invalidate();
    }

    public void removeAllViews() {
        removeAllViewsInLayout();
        requestLayout();
        invalidate();
    }

    public void removeAllViewsInLayout() {
        for (int i = children.size() - 1; i >= 0; i--) removeViewInternal(i);
    }

    public void removeViewImmediate(View view) {
        removeView(view);
    }

    private void removeViewInternal(int index) {
        View child = children.get(index);
        if (child == focusedChild) child.clearFocus();
        if (child.attachInfo != null) child.dispatchDetachedFromWindow();
        children.remove(index);
        child.assignParent(null);
        if (hierarchyListener != null) hierarchyListener.onChildViewRemoved(this, child);
        onViewRemoved(child);
    }

    public int getChildCount() {
        return children.size();
    }

    public View getChildAt(int index) {
        return index >= 0 && index < children.size() ? children.get(index) : null;
    }

    public int indexOfChild(View child) {
        return children.indexOf(child);
    }

    public void bringChildToFront(View child) {
        if (children.remove(child)) {
            children.add(child);
            requestLayout();
            invalidate();
        }
    }

    public void startViewTransition(View view) {}
    public void endViewTransition(View view) {}
    public boolean isTransitionGroup() { return transitionGroup; }
    public void setTransitionGroup(boolean isTransitionGroup) { transitionGroup = isTransitionGroup; }
    public android.animation.LayoutTransition getLayoutTransition() { return null; }
    public void setLayoutTransition(android.animation.LayoutTransition transition) {}
    public ViewGroupOverlay getOverlay() { return new ViewGroupOverlay(); }

    // ---- layout params ---------------------------------------------------------------------------

    protected LayoutParams generateDefaultLayoutParams() {
        return new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
    }

    protected LayoutParams generateLayoutParams(LayoutParams p) {
        return p;
    }

    public LayoutParams generateLayoutParams(AttributeSet attrs) {
        return new LayoutParams(getContext(), attrs);
    }

    protected boolean checkLayoutParams(LayoutParams p) {
        return p != null;
    }

    // ---- measuring and layout --------------------------------------------------------------------

    /** As Android's: the spec a child gets from its parent's spec, the padding taken and its own size. */
    public static int getChildMeasureSpec(int spec, int padding, int childDimension) {
        int specMode = MeasureSpec.getMode(spec), specSize = MeasureSpec.getSize(spec);
        int size = Math.max(0, specSize - padding);
        int resultSize = 0, resultMode = 0;
        switch (specMode) {
            case MeasureSpec.EXACTLY:
                if (childDimension >= 0) { resultSize = childDimension; resultMode = MeasureSpec.EXACTLY; }
                else if (childDimension == LayoutParams.MATCH_PARENT) { resultSize = size; resultMode = MeasureSpec.EXACTLY; }
                else if (childDimension == LayoutParams.WRAP_CONTENT) { resultSize = size; resultMode = MeasureSpec.AT_MOST; }
                break;
            case MeasureSpec.AT_MOST:
                if (childDimension >= 0) { resultSize = childDimension; resultMode = MeasureSpec.EXACTLY; }
                else if (childDimension == LayoutParams.MATCH_PARENT) { resultSize = size; resultMode = MeasureSpec.AT_MOST; }
                else if (childDimension == LayoutParams.WRAP_CONTENT) { resultSize = size; resultMode = MeasureSpec.AT_MOST; }
                break;
            default:
                if (childDimension >= 0) { resultSize = childDimension; resultMode = MeasureSpec.EXACTLY; }
                else { resultSize = 0; resultMode = MeasureSpec.UNSPECIFIED; }
        }
        return MeasureSpec.makeMeasureSpec(resultSize, resultMode);
    }

    protected void measureChildren(int widthMeasureSpec, int heightMeasureSpec) {
        for (View child : children) {
            if (child.getVisibility() != GONE) measureChild(child, widthMeasureSpec, heightMeasureSpec);
        }
    }

    protected void measureChild(View child, int parentWidthMeasureSpec, int parentHeightMeasureSpec) {
        LayoutParams lp = child.getLayoutParams();
        child.measure(getChildMeasureSpec(parentWidthMeasureSpec, getPaddingLeft() + getPaddingRight(), lp.width),
                getChildMeasureSpec(parentHeightMeasureSpec, getPaddingTop() + getPaddingBottom(), lp.height));
    }

    protected void measureChildWithMargins(View child, int parentWidthMeasureSpec, int widthUsed,
                                           int parentHeightMeasureSpec, int heightUsed) {
        LayoutParams lp = child.getLayoutParams();
        int h = getPaddingLeft() + getPaddingRight() + widthUsed, v = getPaddingTop() + getPaddingBottom() + heightUsed;
        if (lp instanceof MarginLayoutParams) {
            MarginLayoutParams m = (MarginLayoutParams) lp;
            h += m.leftMargin + m.rightMargin;
            v += m.topMargin + m.bottomMargin;
        }
        child.measure(getChildMeasureSpec(parentWidthMeasureSpec, h, lp.width), getChildMeasureSpec(parentHeightMeasureSpec, v, lp.height));
    }

    /**
     * Android's ViewGroup leaves this abstract. The runtime's own groups (FrameLayout, LinearLayout and
     * the like) stack their children at their padding, which is all a described dialog needs; a group of
     * a plugin's or a library's overrides it, as on Android.
     */
    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        for (View child : children) {
            if (child.getVisibility() == GONE) continue;
            int cl = getPaddingLeft(), ct = getPaddingTop();
            LayoutParams lp = child.getLayoutParams();
            if (lp instanceof MarginLayoutParams) {
                cl += ((MarginLayoutParams) lp).leftMargin;
                ct += ((MarginLayoutParams) lp).topMargin;
            }
            child.layout(cl, ct, cl + child.getMeasuredWidth(), ct + child.getMeasuredHeight());
        }
    }

    /** The runtime's own groups size as a frame: the largest child plus padding. */
    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int maxW = 0, maxH = 0, state = 0;
        for (View child : children) {
            if (child.getVisibility() == GONE) continue;
            measureChildWithMargins(child, widthMeasureSpec, 0, heightMeasureSpec, 0);
            int w = child.getMeasuredWidth(), h = child.getMeasuredHeight();
            LayoutParams lp = child.getLayoutParams();
            if (lp instanceof MarginLayoutParams) {
                MarginLayoutParams m = (MarginLayoutParams) lp;
                w += m.leftMargin + m.rightMargin;
                h += m.topMargin + m.bottomMargin;
            }
            maxW = Math.max(maxW, w);
            maxH = Math.max(maxH, h);
            state = combineMeasuredStates(state, child.getMeasuredState());
        }
        maxW = Math.max(maxW + getPaddingLeft() + getPaddingRight(), getSuggestedMinimumWidth());
        maxH = Math.max(maxH + getPaddingTop() + getPaddingBottom(), getSuggestedMinimumHeight());
        setMeasuredDimension(resolveSizeAndState(maxW, widthMeasureSpec, state),
                resolveSizeAndState(maxH, heightMeasureSpec, state << MEASURED_HEIGHT_STATE_SHIFT));
    }

    public void setClipChildren(boolean clipChildren) { this.clipChildren = clipChildren; }
    public boolean getClipChildren() { return clipChildren; }
    public void setClipToPadding(boolean clipToPadding) { this.clipToPadding = clipToPadding; }
    public boolean getClipToPadding() { return clipToPadding; }
    public void setLayoutMode(int layoutMode) { this.layoutMode = layoutMode; }
    public int getLayoutMode() { return layoutMode; }
    public void setMotionEventSplittingEnabled(boolean split) { splitMotionEvents = split; }
    public boolean isMotionEventSplittingEnabled() { return splitMotionEvents; }
    public boolean shouldDelayChildPressedState() { return true; }
    public int getNestedScrollAxes() { return SCROLL_AXIS_NONE; }
    public void requestDisallowInterceptTouchEvent(boolean disallowIntercept) {
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(disallowIntercept);
    }
    public boolean onInterceptTouchEvent(MotionEvent ev) { return false; }
    public boolean onRequestSendAccessibilityEvent(View child, android.view.accessibility.AccessibilityEvent event) { return true; }
    public PointerIcon onResolvePointerIcon(MotionEvent event, int pointerIndex) { return null; }

    public void offsetDescendantRectToMyCoords(View descendant, android.graphics.Rect rect) {
        offsetRect(descendant, rect, 1);
    }

    public void offsetRectIntoDescendantCoords(View descendant, android.graphics.Rect rect) {
        offsetRect(descendant, rect, -1);
    }

    private void offsetRect(View descendant, android.graphics.Rect rect, int sign) {
        View v = descendant;
        ViewParent p = v.getParent();
        while (p instanceof View && v != this) {
            int dx = v.left - ((View) p).scrollX, dy = v.top - ((View) p).scrollY;
            rect.left += sign * dx; rect.right += sign * dx; rect.top += sign * dy; rect.bottom += sign * dy;
            v = (View) p;
            p = v.getParent();
        }
        if (v != this) throw new IllegalArgumentException("parameter must be a descendant of this view");
    }

    public ViewParent invalidateChildInParent(int[] location, android.graphics.Rect dirty) {
        return getParent();
    }

    public void onDescendantInvalidated(View child, View target) {
        if (getParent() != null) getParent().onDescendantInvalidated(this, target);
    }

    // ---- window ----------------------------------------------------------------------------------

    @Override
    void dispatchAttachedToWindow(AttachInfo info, int visibility) {
        super.dispatchAttachedToWindow(info, visibility);
        for (View child : new ArrayList<>(children)) child.dispatchAttachedToWindow(info, visibility | child.getVisibility());
    }

    @Override
    void dispatchDetachedFromWindow() {
        for (View child : new ArrayList<>(children)) child.dispatchDetachedFromWindow();
        super.dispatchDetachedFromWindow();
    }

    @Override
    public void dispatchWindowFocusChanged(boolean hasFocus) {
        super.dispatchWindowFocusChanged(hasFocus);
        for (View child : new ArrayList<>(children)) child.dispatchWindowFocusChanged(hasFocus);
    }

    @Override
    public void dispatchConfigurationChanged(android.content.res.Configuration newConfig) {
        super.dispatchConfigurationChanged(newConfig);
        for (View child : new ArrayList<>(children)) child.dispatchConfigurationChanged(newConfig);
    }

    @Override
    protected void dispatchSaveInstanceState(android.util.SparseArray<android.os.Parcelable> container) {
        super.dispatchSaveInstanceState(container);
        for (View child : children) if (child.isSaveFromParentEnabled()) child.dispatchSaveInstanceState(container);
    }

    @Override
    protected void dispatchRestoreInstanceState(android.util.SparseArray<android.os.Parcelable> container) {
        super.dispatchRestoreInstanceState(container);
        for (View child : children) if (child.isSaveFromParentEnabled()) child.dispatchRestoreInstanceState(container);
    }

    @Override
    protected void dispatchDraw(android.graphics.Canvas canvas) {
        long drawingTime = getDrawingTime();
        for (View child : new ArrayList<>(children)) {
            if (child.getVisibility() == VISIBLE) drawChild(canvas, child, drawingTime);
        }
    }

    protected boolean drawChild(android.graphics.Canvas canvas, View child, long drawingTime) {
        child.draw(canvas);
        return false;
    }

    // ---- focus -----------------------------------------------------------------------------------

    @Override
    public void requestChildFocus(View child, View focused) {
        if (descendantFocusability == FOCUS_BLOCK_DESCENDANTS) return;
        if (isFocused()) unFocus();
        if (focusedChild != child) {
            if (focusedChild != null && focusedChild != focused) {
                View old = focusedChild.findFocus();
                if (old != null && old != focused) old.unFocus();
            }
            focusedChild = child;
        }
        if (getParent() != null) getParent().requestChildFocus(this, focused);
    }

    /** A descendant lost focus (View.unFocus): forget it, and tell the parents. */
    void childLostFocus(View child) {
        if (focusedChild == child) {
            focusedChild = null;
            if (getParent() instanceof ViewGroup) ((ViewGroup) getParent()).childLostFocus(this);
        }
    }

    @Override
    public void clearChildFocus(View child) {
        focusedChild = null;
        if (getParent() != null) getParent().clearChildFocus(this);
    }

    @Override
    public void clearFocus() {
        if (focusedChild == null) {
            super.clearFocus();
        } else {
            View focused = focusedChild.findFocus();
            if (focused != null) focused.clearFocus();
            focusedChild = null;
        }
    }

    public View getFocusedChild() {
        return focusedChild;
    }

    @Override
    public boolean hasFocus() {
        return isFocused() || focusedChild != null;
    }

    @Override
    public View findFocus() {
        if (isFocused()) return this;
        return focusedChild != null ? focusedChild.findFocus() : null;
    }

    @Override
    public boolean hasFocusable() {
        if (getVisibility() != VISIBLE) return false;
        if (isFocusable()) return true;
        if (descendantFocusability == FOCUS_BLOCK_DESCENDANTS) return false;
        for (View child : children) if (child.hasFocusable()) return true;
        return false;
    }

    @Override
    public boolean requestFocus(int direction, android.graphics.Rect previouslyFocusedRect) {
        switch (descendantFocusability) {
            case FOCUS_BLOCK_DESCENDANTS:
                return super.requestFocus(direction, previouslyFocusedRect);
            case FOCUS_BEFORE_DESCENDANTS:
                return super.requestFocus(direction, previouslyFocusedRect) || onRequestFocusInDescendants(direction, previouslyFocusedRect);
            default:
                return onRequestFocusInDescendants(direction, previouslyFocusedRect) || super.requestFocus(direction, previouslyFocusedRect);
        }
    }

    protected boolean onRequestFocusInDescendants(int direction, android.graphics.Rect previouslyFocusedRect) {
        List<View> order = new ArrayList<>(children);
        if (direction == FOCUS_UP || direction == FOCUS_LEFT || direction == FOCUS_BACKWARD) java.util.Collections.reverse(order);
        for (View child : order) {
            if (child.getVisibility() == VISIBLE && child.requestFocus(direction, previouslyFocusedRect)) return true;
        }
        return false;
    }

    @Override
    public void addFocusables(ArrayList<View> views, int direction, int focusableMode) {
        if (descendantFocusability != FOCUS_AFTER_DESCENDANTS || children.isEmpty()) super.addFocusables(views, direction, focusableMode);
        if (descendantFocusability != FOCUS_BLOCK_DESCENDANTS) {
            for (View child : children) if (child.getVisibility() == VISIBLE) child.addFocusables(views, direction, focusableMode);
        }
        if (descendantFocusability == FOCUS_AFTER_DESCENDANTS && !children.isEmpty()) super.addFocusables(views, direction, focusableMode);
    }

    @Override
    public View focusSearch(View focused, int direction) {
        return getParent() != null ? getParent().focusSearch(focused, direction) : null;
    }

    @Override
    public void addKeyboardNavigationClusters(java.util.Collection<View> views, int direction) {
        super.addKeyboardNavigationClusters(views, direction);
        for (View child : children) child.addKeyboardNavigationClusters(views, direction);
    }

    // ---- keys ------------------------------------------------------------------------------------

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (isFocused()) return super.dispatchKeyEvent(event);
        return focusedChild != null && focusedChild.dispatchKeyEvent(event);
    }

    @Override
    public boolean dispatchKeyEventPreIme(KeyEvent event) {
        if (isFocused()) return super.dispatchKeyEventPreIme(event);
        return focusedChild != null && focusedChild.dispatchKeyEventPreIme(event);
    }

    @Override
    public boolean dispatchKeyShortcutEvent(KeyEvent event) {
        if (isFocused()) return super.dispatchKeyShortcutEvent(event);
        return focusedChild != null && focusedChild.dispatchKeyShortcutEvent(event);
    }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent event) {
        return false;
    }

    public void dispatchProvideStructure(ViewStructure structure) {}

    public void dispatchProvideAutofillStructure(ViewStructure structure, int flags) {}

    // ---- lookup ----------------------------------------------------------------------------------

    @Override
    <T extends View> T findViewTraversal(int id) {
        T self = super.findViewTraversal(id);
        if (self != null) return self;
        for (View v : children) {
            T found = v.findViewTraversal(id);
            if (found != null) return found;
        }
        return null;
    }

    @Override
    <T extends View> T findViewWithTagTraversal(Object tag) {
        T self = super.findViewWithTagTraversal(tag);
        if (self != null) return self;
        for (View v : children) {
            T found = v.findViewWithTagTraversal(tag);
            if (found != null) return found;
        }
        return null;
    }
}
