// SPDX-License-Identifier: GPL-3.0-or-later
// A view-tree node. Plugin settings screens are described to the native app
// (org.csweb.compat.ui.DialogProtocol), which renders them, so nothing is drawn and no touch input
// arrives. Views do measure, lay out and attach to a window as on Android (ViewRootImpl runs the
// traversals), because views that build their content there, such as Jetpack Compose's, only work
// that way. Keys reach a view only when the runtime dispatches one.
package android.view;

import android.content.Context;
import android.graphics.Rect;
import android.util.AttributeSet;

public class View implements android.graphics.drawable.Drawable.Callback, KeyEvent.Callback {
    public static final int NO_ID = -1;
    public static final int VISIBLE = 0x0, INVISIBLE = 0x4, GONE = 0x8;
    public static final int LAYOUT_DIRECTION_LTR = 0, LAYOUT_DIRECTION_RTL = 1, LAYOUT_DIRECTION_INHERIT = 2,
            LAYOUT_DIRECTION_LOCALE = 3;
    public static final int TEXT_DIRECTION_INHERIT = 0, TEXT_DIRECTION_LTR = 3, TEXT_DIRECTION_RTL = 4;
    public static final int FOCUS_BACKWARD = 0x1, FOCUS_FORWARD = 0x2, FOCUS_LEFT = 0x11, FOCUS_UP = 0x21,
            FOCUS_RIGHT = 0x42, FOCUS_DOWN = 0x82;
    public static final int NOT_FOCUSABLE = 0, FOCUSABLE = 1, FOCUSABLE_AUTO = 0x10;
    public static final int FOCUSABLES_ALL = 0, FOCUSABLES_TOUCH_MODE = 1;
    public static final int LAYER_TYPE_NONE = 0, LAYER_TYPE_SOFTWARE = 1, LAYER_TYPE_HARDWARE = 2;
    public static final int OVER_SCROLL_ALWAYS = 0, OVER_SCROLL_IF_CONTENT_SCROLLS = 1, OVER_SCROLL_NEVER = 2;
    public static final int IMPORTANT_FOR_ACCESSIBILITY_AUTO = 0, IMPORTANT_FOR_ACCESSIBILITY_YES = 1,
            IMPORTANT_FOR_ACCESSIBILITY_NO = 2, IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS = 4;
    public static final int IMPORTANT_FOR_AUTOFILL_AUTO = 0, IMPORTANT_FOR_AUTOFILL_YES = 1, IMPORTANT_FOR_AUTOFILL_NO = 2,
            IMPORTANT_FOR_AUTOFILL_YES_EXCLUDE_DESCENDANTS = 4, IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS = 8;
    public static final int IMPORTANT_FOR_CONTENT_CAPTURE_AUTO = 0, IMPORTANT_FOR_CONTENT_CAPTURE_YES = 1,
            IMPORTANT_FOR_CONTENT_CAPTURE_NO = 2;
    public static final int ACCESSIBILITY_LIVE_REGION_NONE = 0, ACCESSIBILITY_LIVE_REGION_POLITE = 1,
            ACCESSIBILITY_LIVE_REGION_ASSERTIVE = 2;
    public static final int AUTOFILL_TYPE_NONE = 0, AUTOFILL_TYPE_TEXT = 1, AUTOFILL_TYPE_TOGGLE = 2,
            AUTOFILL_TYPE_LIST = 3, AUTOFILL_TYPE_DATE = 4;
    public static final int SYSTEM_UI_FLAG_VISIBLE = 0, SYSTEM_UI_FLAG_LOW_PROFILE = 1, SYSTEM_UI_FLAG_HIDE_NAVIGATION = 2,
            SYSTEM_UI_FLAG_FULLSCREEN = 4, SYSTEM_UI_FLAG_LAYOUT_STABLE = 0x100,
            SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION = 0x200, SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN = 0x400,
            SYSTEM_UI_FLAG_IMMERSIVE = 0x800, SYSTEM_UI_FLAG_IMMERSIVE_STICKY = 0x1000;
    public static final int SCROLL_AXIS_NONE = 0, SCROLL_AXIS_HORIZONTAL = 1, SCROLL_AXIS_VERTICAL = 2;
    public static final int DRAG_FLAG_GLOBAL = 0x100;
    public static final int MEASURED_SIZE_MASK = 0x00ffffff, MEASURED_STATE_MASK = 0xff000000,
            MEASURED_HEIGHT_STATE_SHIFT = 16, MEASURED_STATE_TOO_SMALL = 0x01000000;

    /** Android's MeasureSpec: a size and a mode packed in an int. */
    public static class MeasureSpec {
        private static final int MODE_SHIFT = 30, MODE_MASK = 0x3 << MODE_SHIFT;
        public static final int UNSPECIFIED = 0, EXACTLY = 1 << MODE_SHIFT, AT_MOST = 2 << MODE_SHIFT;

        public static int makeMeasureSpec(int size, int mode) {
            return (size & ~MODE_MASK) | (mode & MODE_MASK);
        }

        public static int getMode(int measureSpec) {
            return measureSpec & MODE_MASK;
        }

        public static int getSize(int measureSpec) {
            return measureSpec & ~MODE_MASK;
        }

        public static String toString(int measureSpec) {
            int mode = getMode(measureSpec);
            return "MeasureSpec: " + (mode == UNSPECIFIED ? "UNSPECIFIED " : mode == EXACTLY ? "EXACTLY " : "AT_MOST ") + getSize(measureSpec);
        }
    }

    public interface OnFocusChangeListener {
        void onFocusChange(View v, boolean hasFocus);
    }

    public interface OnClickListener {
        void onClick(View v);
    }

    public interface OnLongClickListener {
        boolean onLongClick(View v);
    }

    public interface OnKeyListener {
        boolean onKey(View v, int keyCode, KeyEvent event);
    }

    public interface OnTouchListener {
        boolean onTouch(View v, MotionEvent event);
    }

    public interface OnHoverListener {
        boolean onHover(View v, MotionEvent event);
    }

    public interface OnGenericMotionListener {
        boolean onGenericMotion(View v, MotionEvent event);
    }

    public interface OnDragListener {
        boolean onDrag(View v, DragEvent event);
    }

    public interface OnUnhandledKeyEventListener {
        boolean onUnhandledKeyEvent(View v, KeyEvent event);
    }

    public interface OnLayoutChangeListener {
        void onLayoutChange(View v, int left, int top, int right, int bottom, int oldLeft, int oldTop, int oldRight, int oldBottom);
    }

    public interface OnScrollChangeListener {
        void onScrollChange(View v, int scrollX, int scrollY, int oldScrollX, int oldScrollY);
    }

    public interface OnSystemUiVisibilityChangeListener {
        void onSystemUiVisibilityChange(int visibility);
    }

    /** Types only (implemented by AndroidX Fragment and its view factory); never called headless. */
    public interface OnCreateContextMenuListener {
        void onCreateContextMenu(ContextMenu menu, View v, ContextMenu.ContextMenuInfo menuInfo);
    }

    public interface OnAttachStateChangeListener {
        void onViewAttachedToWindow(View v);

        void onViewDetachedFromWindow(View v);
    }

    public interface OnApplyWindowInsetsListener {
        WindowInsets onApplyWindowInsets(View v, WindowInsets insets);
    }

    /** Accessibility services do not run in the runtime (AccessibilityManager): a delegate is kept, its defaults do nothing. */
    public static class AccessibilityDelegate {
        public void sendAccessibilityEvent(View host, int eventType) {}
        public boolean performAccessibilityAction(View host, int action, android.os.Bundle args) { return host.performAccessibilityActionInternal(action, args); }
        public void sendAccessibilityEventUnchecked(View host, android.view.accessibility.AccessibilityEvent event) {}
        public boolean dispatchPopulateAccessibilityEvent(View host, android.view.accessibility.AccessibilityEvent event) { return false; }
        public void onPopulateAccessibilityEvent(View host, android.view.accessibility.AccessibilityEvent event) {}
        public void onInitializeAccessibilityEvent(View host, android.view.accessibility.AccessibilityEvent event) {}
        public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {}
        public void addExtraDataToAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info, String extraDataKey, android.os.Bundle arguments) {}
        public boolean onRequestSendAccessibilityEvent(ViewGroup host, View child, android.view.accessibility.AccessibilityEvent event) { return true; }
        public android.view.accessibility.AccessibilityNodeProvider getAccessibilityNodeProvider(View host) { return null; }
    }

    public static class DragShadowBuilder {
        private final java.lang.ref.WeakReference<View> view;

        public DragShadowBuilder(View view) {
            this.view = new java.lang.ref.WeakReference<>(view);
        }

        public DragShadowBuilder() {
            this.view = new java.lang.ref.WeakReference<>(null);
        }

        public final View getView() { return view.get(); }
        public void onProvideShadowMetrics(android.graphics.Point outShadowSize, android.graphics.Point outShadowTouchPoint) {}
        public void onDrawShadow(android.graphics.Canvas canvas) {}
    }

    public static class BaseSavedState extends android.view.AbsSavedState {
        public BaseSavedState(android.os.Parcel source) {
            super(source);
        }

        public BaseSavedState(android.os.Parcelable superState) {
            super(superState);
        }
    }

    /** What a view shares with every view of its window while attached (Android's View.AttachInfo). */
    static final class AttachInfo {
        final ViewRootImpl root;
        final android.os.Handler handler;
        final ViewTreeObserver treeObserver = new ViewTreeObserver();
        final android.os.IBinder windowToken = new android.os.Binder();
        View rootView;
        long drawingTime;
        boolean hasWindowFocus;
        int windowVisibility = VISIBLE;
        boolean inTouchMode;
        View focused;
        final KeyEvent.DispatcherState keyDispatchState = new KeyEvent.DispatcherState();

        AttachInfo(ViewRootImpl root, android.os.Handler handler) {
            this.root = root;
            this.handler = handler;
        }
    }

    // Android's private flags, as far as they are kept here.
    private static final int PFLAG_FORCE_LAYOUT = 0x1000, PFLAG_LAYOUT_REQUIRED = 0x2000,
            PFLAG_MEASURED_DIMENSION_SET = 0x800, PFLAG_IS_LAID_OUT = 0x4, PFLAG_FOCUSED = 0x2,
            PFLAG_INVALIDATED = 0x80000000, PFLAG_PRESSED = 0x4000, PFLAG_SELECTED = 0x8,
            PFLAG_ACTIVATED = 0x40000000, PFLAG_WILL_NOT_DRAW = 0x80, PFLAG_HAS_BOUNDS = 0x10;

    private final Context context;
    private int id = NO_ID;
    private Object tag;
    private android.util.SparseArray<Object> keyedTags;
    private int visibility = VISIBLE;
    private boolean enabled = true;
    private ViewParent parent;
    private ViewGroup.LayoutParams layoutParams;
    private OnClickListener onClick;
    private OnLongClickListener onLongClick;
    private OnKeyListener onKey;
    private OnTouchListener onTouch;
    private OnFocusChangeListener onFocusChange;
    private android.animation.StateListAnimator stateListAnimator;
    private int paddingLeft, paddingTop, paddingRight, paddingBottom;
    private boolean paddingRelative;
    private android.graphics.drawable.Drawable background;
    private CharSequence contentDescription;
    private boolean clickable, focusable, longClickable;
    private float alpha = 1f;
    private static final java.util.concurrent.atomic.AtomicInteger NEXT_ID = new java.util.concurrent.atomic.AtomicInteger(1);
    private static final java.util.concurrent.atomic.AtomicLong NEXT_DRAWING_ID = new java.util.concurrent.atomic.AtomicLong(1);
    private final long drawingId = NEXT_DRAWING_ID.getAndIncrement();

    int privateFlags = PFLAG_FORCE_LAYOUT;
    int left, top, right, bottom;
    private int measuredWidth, measuredHeight, oldWidthMeasureSpec = Integer.MIN_VALUE, oldHeightMeasureSpec = Integer.MIN_VALUE;
    private int minWidth, minHeight;
    AttachInfo attachInfo;
    private ViewTreeObserver floatingTreeObserver;
    private java.util.List<Object[]> pendingPosts;
    private java.util.List<OnAttachStateChangeListener> attachListeners;
    private java.util.List<OnLayoutChangeListener> layoutListeners;
    private java.util.List<OnUnhandledKeyEventListener> unhandledKeyListeners;
    int scrollX, scrollY;
    private int layoutDirection = LAYOUT_DIRECTION_INHERIT;

    /** View.generateViewId: ids from 1 that never collide with aapt's (0x7f......) resource ids. */
    public static int generateViewId() {
        for (;;) {
            int result = NEXT_ID.get();
            int next = result + 1;
            if (next > 0x00FFFFFF) next = 1;
            if (NEXT_ID.compareAndSet(result, next)) return result;
        }
    }

    public View(Context context) {
        this.context = context;
    }

    public View(Context context, AttributeSet attrs) {
        this(context);
    }

    public View(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context);
    }

    public View(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        this(context);
    }

    public final Context getContext() {
        return context;
    }

    public android.content.res.Resources getResources() {
        return context == null ? null : context.getResources();
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public Object getTag() {
        return tag;
    }

    public void setTag(Object tag) {
        this.tag = tag;
    }

    /** Keyed tags, as Android's: AndroidX keeps a view tree's lifecycle, view-model and saved-state owners here. */
    public Object getTag(int key) {
        return keyedTags == null ? null : keyedTags.get(key);
    }

    public void setTag(int key, Object tag) {
        if ((key >>> 24) < 2) throw new IllegalArgumentException("The key must be an application-specific resource id.");
        if (keyedTags == null) keyedTags = new android.util.SparseArray<>(2);
        keyedTags.put(key, tag);
    }

    public int getVisibility() {
        return visibility;
    }

    public void setVisibility(int visibility) {
        int old = this.visibility;
        this.visibility = visibility;
        if (old != visibility) {
            if (old == GONE || visibility == GONE) requestLayout();
            invalidate();
            if (visibility != VISIBLE && isFocused()) clearFocus();
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        if (this.enabled == enabled) return;
        this.enabled = enabled;
        refreshDrawableState();
    }

    // Drawable state, as Android's: the state attributes (android:state_*) a view is in, which its
    // drawables (a selector background) follow. Nothing is drawn; widgets and AppCompat's tints read it.
    public static final int[] EMPTY_STATE_SET = {};
    public static final int[] ENABLED_STATE_SET = {0x0101009e};
    public static final int[] FOCUSED_STATE_SET = {0x0101009c};
    public static final int[] SELECTED_STATE_SET = {0x010100a1};
    public static final int[] PRESSED_STATE_SET = {0x010100a7};
    public static final int[] WINDOW_FOCUSED_STATE_SET = {0x0101009d};
    public static final int[] ENABLED_FOCUSED_STATE_SET = {0x0101009e, 0x0101009c};
    private static final int STATE_ACTIVATED = 0x010102fe, STATE_HOVERED = 0x01010367;
    private int[] drawableState;
    private boolean drawableStateDirty = true;

    public final int[] getDrawableState() {
        if (drawableState == null || drawableStateDirty) {
            drawableState = onCreateDrawableState(0);
            drawableStateDirty = false;
        }
        return drawableState;
    }

    /** The view's states, with room for `extraSpace` more that a subclass merges in. */
    protected int[] onCreateDrawableState(int extraSpace) {
        int[] all = new int[7 + extraSpace];
        int n = 0;
        if ((privateFlags & PFLAG_PRESSED) != 0) all[n++] = 0x010100a7;
        if (enabled) all[n++] = 0x0101009e;
        if (isFocused()) all[n++] = 0x0101009c;
        if ((privateFlags & PFLAG_SELECTED) != 0) all[n++] = 0x010100a1;
        if (hasWindowFocus()) all[n++] = 0x0101009d;
        if ((privateFlags & PFLAG_ACTIVATED) != 0) all[n++] = STATE_ACTIVATED;
        if (isHovered()) all[n++] = STATE_HOVERED;
        return java.util.Arrays.copyOf(all, n + extraSpace);
    }

    /** As Android's: `additionalState` written into the free space at the end of `baseState`. */
    protected static int[] mergeDrawableStates(int[] baseState, int[] additionalState) {
        int i = baseState.length - 1;
        while (i >= 0 && baseState[i] == 0) i--;
        System.arraycopy(additionalState, 0, baseState, i + 1, additionalState.length);
        return baseState;
    }

    public void refreshDrawableState() {
        drawableStateDirty = true;
        drawableStateChanged();
        ViewParent p = parent;
        if (p instanceof ViewGroup && ((ViewGroup) p).isAddStatesFromChildren()) ((ViewGroup) p).childDrawableStateChanged(this);
    }

    /** Passes the new state to the view's drawables (its background and foreground). */
    protected void drawableStateChanged() {
        int[] state = getDrawableState();
        android.graphics.drawable.Drawable bg = getBackground();
        if (bg != null && bg.isStateful()) bg.setState(state);
        if (foreground != null && foreground.isStateful()) foreground.setState(state);
    }

    public void drawableHotspotChanged(float x, float y) {}

    public void dispatchDrawableHotspotChanged(float x, float y) {}

    public void jumpDrawablesToCurrentState() {
        android.graphics.drawable.Drawable bg = getBackground();
        if (bg != null) bg.jumpToCurrentState();
    }

    /** Whether `who` is one of this view's own drawables (so its invalidations are this view's). */
    protected boolean verifyDrawable(android.graphics.drawable.Drawable who) {
        return who != null && (who == getBackground() || who == foreground);
    }

    private android.graphics.drawable.Drawable foreground;

    public void setForeground(android.graphics.drawable.Drawable foreground) {
        if (this.foreground == foreground) return;
        if (this.foreground != null) this.foreground.setCallback(null);
        this.foreground = foreground;
        if (foreground != null) {
            foreground.setCallback(this);
            if (foreground.isStateful()) foreground.setState(getDrawableState());
        }
        invalidate();
    }

    public android.graphics.drawable.Drawable getForeground() {
        return foreground;
    }

    private int foregroundGravity = Gravity.START | Gravity.TOP;

    public void setForegroundGravity(int gravity) { foregroundGravity = gravity; }
    public int getForegroundGravity() { return foregroundGravity; }

    /** Called by the inflater when the view's children from XML have been added. */
    protected void onFinishInflate() {}

    /** Android's legacy insets callback: the runtime's window has no system bars, so nothing is consumed. */
    protected boolean fitSystemWindows(android.graphics.Rect insets) {
        return false;
    }

    public void cancelLongPress() {}

    /** No text baseline (-1), as Android's View. */
    public int getBaseline() {
        return -1;
    }

    public final ViewParent getParent() {
        return parent;
    }

    void assignParent(ViewParent parent) {
        this.parent = parent;
    }

    public ViewParent getParentForAccessibility() {
        return parent;
    }

    public ViewGroup.LayoutParams getLayoutParams() {
        return layoutParams;
    }

    public void setLayoutParams(ViewGroup.LayoutParams params) {
        if (params == null) throw new NullPointerException("Layout parameters cannot be null");
        layoutParams = params;
        requestLayout();
    }

    /** ViewGroup.addViewInLayout: the params without asking for another layout. */
    void setLayoutParamsSilently(ViewGroup.LayoutParams params) {
        layoutParams = params;
    }

    public void setPadding(int left, int top, int right, int bottom) {
        paddingRelative = false;
        if (paddingLeft != left || paddingTop != top || paddingRight != right || paddingBottom != bottom) {
            paddingLeft = left;
            paddingTop = top;
            paddingRight = right;
            paddingBottom = bottom;
            requestLayout();
        }
    }

    public void setPaddingRelative(int start, int top, int end, int bottom) {
        setPadding(start, top, end, bottom);
        paddingRelative = true;
    }

    public boolean isPaddingRelative() { return paddingRelative; }
    public int getPaddingLeft() { return paddingLeft; }
    public int getPaddingTop() { return paddingTop; }
    public int getPaddingRight() { return paddingRight; }
    public int getPaddingBottom() { return paddingBottom; }
    public int getPaddingStart() { return paddingLeft; }
    public int getPaddingEnd() { return paddingRight; }

    /** Kept, never drawn: the native app styles dialogs itself. Its state follows the view's, as on Android. */
    public void setBackground(android.graphics.drawable.Drawable background) {
        if (this.background == background) return;
        if (this.background != null) this.background.setCallback(null);
        this.background = background;
        if (background != null) {
            background.setCallback(this);
            if (background.isStateful()) background.setState(getDrawableState());
        }
    }

    public void setBackgroundDrawable(android.graphics.drawable.Drawable background) {
        setBackground(background);
    }

    public android.graphics.drawable.Drawable getBackground() {
        return background;
    }

    public void setBackgroundColor(int color) {}

    private android.content.res.ColorStateList backgroundTint;
    private android.graphics.PorterDuff.Mode backgroundTintMode;

    public void setBackgroundTintList(android.content.res.ColorStateList tint) { backgroundTint = tint; }
    public android.content.res.ColorStateList getBackgroundTintList() { return backgroundTint; }
    public void setBackgroundTintMode(android.graphics.PorterDuff.Mode mode) { backgroundTintMode = mode; }
    public android.graphics.PorterDuff.Mode getBackgroundTintMode() { return backgroundTintMode; }

    /** Kept, never run: nothing animates in the headless runtime. */
    public void setStateListAnimator(android.animation.StateListAnimator animator) {
        stateListAnimator = animator;
    }

    public android.animation.StateListAnimator getStateListAnimator() {
        return stateListAnimator;
    }

    public void setOnFocusChangeListener(OnFocusChangeListener l) {
        onFocusChange = l;
    }

    public OnFocusChangeListener getOnFocusChangeListener() {
        return onFocusChange;
    }

    public void setBackgroundResource(int resid) {}

    /** The accessibility label; the dialog protocol uses it as the text of image buttons. */
    public void setContentDescription(CharSequence description) {
        contentDescription = description;
    }

    public CharSequence getContentDescription() {
        return contentDescription;
    }

    public void setClickable(boolean clickable) {
        this.clickable = clickable;
    }

    public boolean isClickable() {
        return clickable || onClick != null;
    }

    public void setLongClickable(boolean longClickable) {
        this.longClickable = longClickable;
    }

    public boolean isLongClickable() {
        return longClickable || onLongClick != null;
    }

    public void setFocusable(boolean focusable) {
        this.focusable = focusable;
        if (!focusable) focusableInTouchMode = false;
    }

    public void setFocusable(int focusable) {
        setFocusable(focusable != NOT_FOCUSABLE);
    }

    public boolean isFocusable() {
        return focusable;
    }

    public int getFocusable() {
        return focusable ? FOCUSABLE : NOT_FOCUSABLE;
    }

    public void setAlpha(float alpha) {
        this.alpha = alpha;
    }

    public float getAlpha() {
        return alpha;
    }

    private float scaleX = 1f, scaleY = 1f, translationX, translationY, translationZ, elevation, rotation, rotationX,
            rotationY, pivotX = Float.NaN, pivotY = Float.NaN;
    private boolean focusableInTouchMode;
    private ViewPropertyAnimator animator;
    private OnApplyWindowInsetsListener insetsListener;

    // Transforms are kept and count in getMatrix (scale and translation; rotation is kept, not applied).
    public void setScaleX(float scale) { scaleX = scale; }
    public void setScaleY(float scale) { scaleY = scale; }
    public float getScaleX() { return scaleX; }
    public float getScaleY() { return scaleY; }
    public void setTranslationX(float x) { translationX = x; }
    public void setTranslationY(float y) { translationY = y; }
    public void setTranslationZ(float z) { translationZ = z; }
    public float getTranslationX() { return translationX; }
    public float getTranslationY() { return translationY; }
    public float getTranslationZ() { return translationZ; }
    public void setRotation(float r) { rotation = r; }
    public void setRotationX(float r) { rotationX = r; }
    public void setRotationY(float r) { rotationY = r; }
    public float getRotation() { return rotation; }
    public float getRotationX() { return rotationX; }
    public float getRotationY() { return rotationY; }
    public void setPivotX(float x) { pivotX = x; }
    public void setPivotY(float y) { pivotY = y; }
    public float getPivotX() { return Float.isNaN(pivotX) ? getWidth() / 2f : pivotX; }
    public float getPivotY() { return Float.isNaN(pivotY) ? getHeight() / 2f : pivotY; }
    public void resetPivot() { pivotX = pivotY = Float.NaN; }
    public float getX() { return left + translationX; }
    public float getY() { return top + translationY; }
    public float getZ() { return elevation + translationZ; }
    public void setX(float x) { setTranslationX(x - left); }
    public void setY(float y) { setTranslationY(y - top); }
    public void setZ(float z) { setTranslationZ(z - elevation); }
    public void setElevation(float elevation) { this.elevation = elevation; }
    public float getElevation() { return elevation; }

    /** The view's transform (scale about the pivot, then translation), as Android's getMatrix. */
    public android.graphics.Matrix getMatrix() {
        android.graphics.Matrix m = new android.graphics.Matrix();
        if (scaleX != 1f || scaleY != 1f) {
            float px = getPivotX(), py = getPivotY();
            m.setScale(scaleX, scaleY);
            m.postTranslate(px - scaleX * px, py - scaleY * py);
        }
        m.postTranslate(translationX, translationY);
        return m;
    }

    /** As Android's (API 29): this view's matrix to the window, the parents' first. */
    public void transformMatrixToGlobal(android.graphics.Matrix matrix) {
        if (parent instanceof View) {
            View p = (View) parent;
            p.transformMatrixToGlobal(matrix);
            matrix.preTranslate(-p.scrollX, -p.scrollY);
        }
        matrix.preTranslate(left, top);
        if (!getMatrix().isIdentity()) matrix.preConcat(getMatrix());
    }

    public void transformMatrixToLocal(android.graphics.Matrix matrix) {
        android.graphics.Matrix global = new android.graphics.Matrix();
        transformMatrixToGlobal(global);
        android.graphics.Matrix inverse = new android.graphics.Matrix();
        if (global.invert(inverse)) matrix.postConcat(inverse);
    }

    /** Ends at once: see ViewPropertyAnimator. */
    public ViewPropertyAnimator animate() {
        if (animator == null) animator = new ViewPropertyAnimator(this);
        return animator;
    }

    /** Drawing order only, and nothing is drawn: the dialog keeps its views in the order they were added. */
    public void bringToFront() {}

    public void setFocusableInTouchMode(boolean focusable) {
        focusableInTouchMode = focusable;
        if (focusable) this.focusable = true;
    }

    public boolean isFocusableInTouchMode() {
        return focusableInTouchMode;
    }

    public void setScrollbarFadingEnabled(boolean fadeScrollbars) {}

    public void setVerticalScrollBarEnabled(boolean enabled) {}

    public void setHorizontalScrollBarEnabled(boolean enabled) {}

    /** Kept; called when the view root applies insets (none on the TV plane: WindowInsets.CONSUMED). */
    public void setOnApplyWindowInsetsListener(OnApplyWindowInsetsListener l) {
        insetsListener = l;
    }

    public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        return insets;
    }

    public WindowInsets dispatchApplyWindowInsets(WindowInsets insets) {
        return insetsListener != null ? insetsListener.onApplyWindowInsets(this, insets) : onApplyWindowInsets(insets);
    }

    public WindowInsets computeSystemWindowInsets(WindowInsets in, Rect outLocalInsets) {
        outLocalInsets.set(0, 0, 0, 0);
        return in;
    }

    public void requestApplyInsets() {}

    public WindowInsets getRootWindowInsets() {
        return attachInfo == null ? null : WindowInsets.CONSUMED;
    }

    private boolean fitsSystemWindows;

    public void setFitsSystemWindows(boolean fit) { fitsSystemWindows = fit; }
    public boolean getFitsSystemWindows() { return fitsSystemWindows; }

    public WindowInsetsController getWindowInsetsController() {
        return null;
    }

    public void setWindowInsetsAnimationCallback(WindowInsetsAnimation.Callback callback) {}

    // ---- measuring -------------------------------------------------------------------------------

    public final int getWidth() { return right - left; }
    public final int getHeight() { return bottom - top; }
    public final int getMeasuredWidth() { return measuredWidth & MEASURED_SIZE_MASK; }
    public final int getMeasuredHeight() { return measuredHeight & MEASURED_SIZE_MASK; }
    public final int getMeasuredWidthAndState() { return measuredWidth; }
    public final int getMeasuredHeightAndState() { return measuredHeight; }

    public final int getMeasuredState() {
        return (measuredWidth & MEASURED_STATE_MASK) | ((measuredHeight >> MEASURED_HEIGHT_STATE_SHIFT) & (MEASURED_STATE_MASK >> MEASURED_HEIGHT_STATE_SHIFT));
    }

    /** As Android's: onMeasure runs when a layout was requested or the specs changed, and must set the dimension. */
    public final void measure(int widthMeasureSpec, int heightMeasureSpec) {
        boolean forceLayout = (privateFlags & PFLAG_FORCE_LAYOUT) == PFLAG_FORCE_LAYOUT;
        boolean specChanged = widthMeasureSpec != oldWidthMeasureSpec || heightMeasureSpec != oldHeightMeasureSpec;
        boolean isSpecExactly = MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.EXACTLY
                && MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.EXACTLY;
        boolean matchesSpecSize = getMeasuredWidth() == MeasureSpec.getSize(widthMeasureSpec)
                && getMeasuredHeight() == MeasureSpec.getSize(heightMeasureSpec);
        boolean needsLayout = specChanged && (!isSpecExactly || !matchesSpecSize);
        if (forceLayout || needsLayout) {
            privateFlags &= ~PFLAG_MEASURED_DIMENSION_SET;
            onMeasure(widthMeasureSpec, heightMeasureSpec);
            if ((privateFlags & PFLAG_MEASURED_DIMENSION_SET) != PFLAG_MEASURED_DIMENSION_SET) {
                throw new IllegalStateException("View with id " + getId() + ": " + getClass().getName()
                        + "#onMeasure() did not set the measured dimension by calling setMeasuredDimension()");
            }
            privateFlags |= PFLAG_LAYOUT_REQUIRED;
        }
        oldWidthMeasureSpec = widthMeasureSpec;
        oldHeightMeasureSpec = heightMeasureSpec;
    }

    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(getDefaultSize(getSuggestedMinimumWidth(), widthMeasureSpec),
                getDefaultSize(getSuggestedMinimumHeight(), heightMeasureSpec));
    }

    protected final void setMeasuredDimension(int measuredWidth, int measuredHeight) {
        this.measuredWidth = measuredWidth;
        this.measuredHeight = measuredHeight;
        privateFlags |= PFLAG_MEASURED_DIMENSION_SET;
    }

    public static int getDefaultSize(int size, int measureSpec) {
        int specMode = MeasureSpec.getMode(measureSpec), specSize = MeasureSpec.getSize(measureSpec);
        return specMode == MeasureSpec.AT_MOST || specMode == MeasureSpec.EXACTLY ? specSize : size;
    }

    public static int resolveSize(int size, int measureSpec) {
        return resolveSizeAndState(size, measureSpec, 0) & MEASURED_SIZE_MASK;
    }

    public static int resolveSizeAndState(int size, int measureSpec, int childMeasuredState) {
        int specMode = MeasureSpec.getMode(measureSpec), specSize = MeasureSpec.getSize(measureSpec);
        int result;
        if (specMode == MeasureSpec.AT_MOST) result = specSize < size ? specSize | MEASURED_STATE_TOO_SMALL : size;
        else if (specMode == MeasureSpec.EXACTLY) result = specSize;
        else result = size;
        return result | (childMeasuredState & MEASURED_STATE_MASK);
    }

    public static int combineMeasuredStates(int curState, int newState) {
        return curState | newState;
    }

    protected int getSuggestedMinimumWidth() {
        return background == null ? minWidth : Math.max(minWidth, background.getMinimumWidth());
    }

    protected int getSuggestedMinimumHeight() {
        return background == null ? minHeight : Math.max(minHeight, background.getMinimumHeight());
    }

    public void setMinimumHeight(int minHeight) { this.minHeight = minHeight; requestLayout(); }
    public void setMinimumWidth(int minWidth) { this.minWidth = minWidth; requestLayout(); }
    public int getMinimumHeight() { return minHeight; }
    public int getMinimumWidth() { return minWidth; }

    // ---- layout ----------------------------------------------------------------------------------

    public final int getLeft() { return left; }
    public final int getTop() { return top; }
    public final int getRight() { return right; }
    public final int getBottom() { return bottom; }
    public final void setLeft(int left) { setFrame(left, top, right, bottom); }
    public final void setTop(int top) { setFrame(left, top, right, bottom); }
    public final void setRight(int right) { setFrame(left, top, right, bottom); }
    public final void setBottom(int bottom) { setFrame(left, top, right, bottom); }

    public void offsetLeftAndRight(int offset) {
        left += offset;
        right += offset;
    }

    public void offsetTopAndBottom(int offset) {
        top += offset;
        bottom += offset;
    }

    /** As Android's: onLayout runs when the frame changed or measuring asked for it; layout listeners follow. */
    public void layout(int l, int t, int r, int b) {
        int oldL = left, oldT = top, oldR = right, oldB = bottom;
        boolean changed = setFrame(l, t, r, b);
        if (changed || (privateFlags & PFLAG_LAYOUT_REQUIRED) == PFLAG_LAYOUT_REQUIRED) {
            onLayout(changed, l, t, r, b);
            privateFlags &= ~PFLAG_LAYOUT_REQUIRED;
            if (layoutListeners != null) {
                for (OnLayoutChangeListener li : new java.util.ArrayList<>(layoutListeners)) {
                    li.onLayoutChange(this, l, t, r, b, oldL, oldT, oldR, oldB);
                }
            }
        }
        privateFlags &= ~PFLAG_FORCE_LAYOUT;
        privateFlags |= PFLAG_IS_LAID_OUT;
    }

    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {}

    protected boolean setFrame(int l, int t, int r, int b) {
        if (left == l && right == r && top == t && bottom == b) return false;
        int oldWidth = right - left, oldHeight = bottom - top;
        left = l;
        top = t;
        right = r;
        bottom = b;
        privateFlags |= PFLAG_HAS_BOUNDS;
        if (r - l != oldWidth || b - t != oldHeight) onSizeChanged(r - l, b - t, oldWidth, oldHeight);
        invalidate();
        return true;
    }

    protected void onSizeChanged(int w, int h, int oldw, int oldh) {}

    public void requestLayout() {
        privateFlags |= PFLAG_FORCE_LAYOUT | PFLAG_INVALIDATED;
        if (parent != null && !parent.isLayoutRequested()) parent.requestLayout();
    }

    public void forceLayout() {
        privateFlags |= PFLAG_FORCE_LAYOUT | PFLAG_INVALIDATED;
    }

    public boolean isLayoutRequested() {
        return (privateFlags & PFLAG_FORCE_LAYOUT) == PFLAG_FORCE_LAYOUT;
    }

    public boolean isLaidOut() {
        return (privateFlags & PFLAG_IS_LAID_OUT) == PFLAG_IS_LAID_OUT;
    }

    public boolean isInLayout() {
        return attachInfo != null && attachInfo.root.isInLayout();
    }

    public void addOnLayoutChangeListener(OnLayoutChangeListener listener) {
        if (layoutListeners == null) layoutListeners = new java.util.ArrayList<>();
        if (!layoutListeners.contains(listener)) layoutListeners.add(listener);
    }

    public void removeOnLayoutChangeListener(OnLayoutChangeListener listener) {
        if (layoutListeners != null) layoutListeners.remove(listener);
    }

    // ---- drawing (nothing reaches a screen) ------------------------------------------------------

    /** Asks for a frame; the view root redraws nothing, but runs its pre-draw and draw listeners. */
    public void invalidate() {
        privateFlags |= PFLAG_INVALIDATED;
        if (attachInfo != null) attachInfo.root.scheduleTraversals();
    }

    public void invalidate(Rect dirty) { invalidate(); }
    public void invalidate(int l, int t, int r, int b) { invalidate(); }
    public void invalidateOutline() {}
    public void postInvalidate() { post(this::invalidate); }
    public void postInvalidateDelayed(long delayMilliseconds) { postDelayed(this::invalidate, delayMilliseconds); }
    public void postInvalidateOnAnimation() { postOnAnimation(this::invalidate); }
    public void postInvalidateOnAnimation(int l, int t, int r, int b) { postInvalidateOnAnimation(); }
    @Override public void invalidateDrawable(android.graphics.drawable.Drawable drawable) { if (verifyDrawable(drawable)) invalidate(); }

    @Override
    public void scheduleDrawable(android.graphics.drawable.Drawable who, Runnable what, long when) {
        if (verifyDrawable(who) && what != null) postDelayed(what, Math.max(0, when - android.os.SystemClock.uptimeMillis()));
    }

    @Override
    public void unscheduleDrawable(android.graphics.drawable.Drawable who, Runnable what) {
        if (verifyDrawable(who) && what != null) removeCallbacks(what);
    }

    public void unscheduleDrawable(android.graphics.drawable.Drawable who) {}

    private boolean hovered;

    public boolean isHovered() { return hovered; }

    public void setHovered(boolean hovered) {
        if (this.hovered == hovered) return;
        this.hovered = hovered;
        refreshDrawableState();
    }

    public void draw(android.graphics.Canvas canvas) {
        onDraw(canvas);
        dispatchDraw(canvas);
    }

    protected void onDraw(android.graphics.Canvas canvas) {}

    protected void dispatchDraw(android.graphics.Canvas canvas) {}

    public void setWillNotDraw(boolean willNotDraw) {
        privateFlags = willNotDraw ? privateFlags | PFLAG_WILL_NOT_DRAW : privateFlags & ~PFLAG_WILL_NOT_DRAW;
    }

    public boolean willNotDraw() {
        return (privateFlags & PFLAG_WILL_NOT_DRAW) != 0;
    }

    public boolean isHardwareAccelerated() { return false; }
    public boolean isOpaque() { return false; }
    public boolean hasOverlappingRendering() { return true; }
    public long getDrawingTime() { return attachInfo == null ? 0 : attachInfo.drawingTime; }
    public long getUniqueDrawingId() { return drawingId; }

    private int layerType = LAYER_TYPE_NONE;
    private Rect clipBounds;

    public void setLayerType(int layerType, android.graphics.Paint paint) { this.layerType = layerType; }
    public int getLayerType() { return layerType; }
    public void setLayerPaint(android.graphics.Paint paint) {}
    public void setClipBounds(Rect clipBounds) { this.clipBounds = clipBounds == null ? null : new Rect(clipBounds); }
    public Rect getClipBounds() { return clipBounds == null ? null : new Rect(clipBounds); }
    public void setOutlineProvider(ViewOutlineProvider provider) {}
    public void setClipToOutline(boolean clipToOutline) {}
    public void setOutlineAmbientShadowColor(int color) {}
    public void setOutlineSpotShadowColor(int color) {}
    public void setRenderEffect(android.graphics.RenderEffect renderEffect) {}
    public void setForceDarkAllowed(boolean allow) {}
    public void setRequestedFrameRate(float frameRate) {}
    public void setDefaultFocusHighlightEnabled(boolean enabled) {}
    public boolean isInEditMode() { return false; }
    public boolean isShowingLayoutBounds() { return false; }

    // ---- window ----------------------------------------------------------------------------------

    public boolean isAttachedToWindow() {
        return attachInfo != null;
    }

    void dispatchAttachedToWindow(AttachInfo info, int visibility) {
        attachInfo = info;
        if (floatingTreeObserver != null) {
            info.treeObserver.merge(floatingTreeObserver);
            floatingTreeObserver = null;
        }
        onAttachedToWindow();
        if (attachListeners != null) {
            for (OnAttachStateChangeListener l : new java.util.ArrayList<>(attachListeners)) l.onViewAttachedToWindow(this);
        }
        if (pendingPosts != null) {
            for (Object[] p : pendingPosts) info.handler.postDelayed((Runnable) p[0], (Long) p[1]);
            pendingPosts = null;
        }
        onWindowVisibilityChanged(visibility | this.visibility);
        if (info.hasWindowFocus) onWindowFocusChanged(true);
    }

    void dispatchDetachedFromWindow() {
        if (attachInfo != null && attachInfo.focused == this) attachInfo.focused = null;
        if (isFocused()) privateFlags &= ~PFLAG_FOCUSED;
        onDetachedFromWindow();
        if (attachListeners != null) {
            for (OnAttachStateChangeListener l : new java.util.ArrayList<>(attachListeners)) l.onViewDetachedFromWindow(this);
        }
        attachInfo = null;
    }

    protected void onAttachedToWindow() {}

    protected void onDetachedFromWindow() {}

    protected void onWindowVisibilityChanged(int visibility) {}

    public void onWindowFocusChanged(boolean hasWindowFocus) {}

    public void dispatchWindowFocusChanged(boolean hasFocus) {
        onWindowFocusChanged(hasFocus);
    }

    public boolean hasWindowFocus() {
        return attachInfo != null && attachInfo.hasWindowFocus;
    }

    public int getWindowVisibility() {
        return attachInfo != null ? attachInfo.windowVisibility : GONE;
    }

    public void addOnAttachStateChangeListener(OnAttachStateChangeListener listener) {
        if (attachListeners == null) attachListeners = new java.util.concurrent.CopyOnWriteArrayList<>();
        attachListeners.add(listener);
    }

    public void removeOnAttachStateChangeListener(OnAttachStateChangeListener listener) {
        if (attachListeners != null) attachListeners.remove(listener);
    }

    public ViewTreeObserver getViewTreeObserver() {
        if (attachInfo != null) return attachInfo.treeObserver;
        if (floatingTreeObserver == null) floatingTreeObserver = new ViewTreeObserver();
        return floatingTreeObserver;
    }

    public View getRootView() {
        if (attachInfo != null && attachInfo.rootView != null) return attachInfo.rootView;
        View v = this;
        while (v.parent instanceof View) v = (View) v.parent;
        return v;
    }

    public android.os.IBinder getWindowToken() {
        return attachInfo == null ? null : attachInfo.windowToken;
    }

    public android.os.IBinder getApplicationWindowToken() {
        return getWindowToken();
    }

    public Display getDisplay() {
        return attachInfo == null ? null : Display.csweb();
    }

    public android.os.Handler getHandler() {
        return attachInfo == null ? null : attachInfo.handler;
    }

    /** As Android's: on the window's handler; before the view is attached, kept until it is. */
    public boolean post(Runnable action) {
        return postDelayed(action, 0);
    }

    public boolean postDelayed(Runnable action, long delayMillis) {
        if (attachInfo != null) return attachInfo.handler.postDelayed(action, delayMillis);
        if (pendingPosts == null) pendingPosts = new java.util.ArrayList<>();
        pendingPosts.add(new Object[] {action, delayMillis});
        return true;
    }

    public void postOnAnimation(Runnable action) {
        if (attachInfo != null) attachInfo.root.choreographer().postCallback(Choreographer.CALLBACK_ANIMATION, action, null);
        else post(action);
    }

    public void postOnAnimationDelayed(Runnable action, long delayMillis) {
        if (attachInfo != null) attachInfo.root.choreographer().postCallbackDelayed(Choreographer.CALLBACK_ANIMATION, action, null, delayMillis);
        else postDelayed(action, delayMillis);
    }

    public boolean removeCallbacks(Runnable action) {
        if (action == null) return true;
        if (attachInfo != null) {
            attachInfo.handler.removeCallbacks(action);
            attachInfo.root.choreographer().removeCallbacks(Choreographer.CALLBACK_ANIMATION, action, null);
        }
        if (pendingPosts != null) pendingPosts.removeIf(p -> p[0] == action);
        return true;
    }

    public boolean isShown() {
        View v = this;
        while (true) {
            if (v.visibility != VISIBLE) return false;
            ViewParent p = v.parent;
            if (p == null) return false;
            if (!(p instanceof View)) return true;
            v = (View) p;
        }
    }

    public void getLocationInWindow(int[] outLocation) {
        float x = left + translationX, y = top + translationY;
        ViewParent p = parent;
        while (p instanceof View) {
            View v = (View) p;
            x += v.left - v.scrollX + v.translationX;
            y += v.top - v.scrollY + v.translationY;
            p = v.parent;
        }
        outLocation[0] = Math.round(x);
        outLocation[1] = Math.round(y);
    }

    /** The window is the whole TV plane, so screen and window coordinates are the same. */
    public void getLocationOnScreen(int[] outLocation) {
        getLocationInWindow(outLocation);
    }

    public boolean getGlobalVisibleRect(Rect r) {
        int[] loc = new int[2];
        getLocationInWindow(loc);
        r.set(loc[0], loc[1], loc[0] + getWidth(), loc[1] + getHeight());
        return isShown() && getWidth() > 0 && getHeight() > 0;
    }

    public boolean getLocalVisibleRect(Rect r) {
        r.set(0, 0, getWidth(), getHeight());
        return isShown() && getWidth() > 0 && getHeight() > 0;
    }

    public void getWindowVisibleDisplayFrame(Rect outRect) {
        android.util.DisplayMetrics m = new android.util.DisplayMetrics();
        m.setToDefaults();
        outRect.set(0, 0, m.widthPixels, m.heightPixels);
    }

    public void getDrawingRect(Rect outRect) {
        outRect.set(scrollX, scrollY, scrollX + getWidth(), scrollY + getHeight());
    }

    public void getHitRect(Rect outRect) {
        outRect.set(left, top, right, bottom);
    }

    public void getFocusedRect(Rect r) {
        getDrawingRect(r);
    }

    public boolean requestRectangleOnScreen(Rect rectangle) {
        return false;
    }

    public boolean requestRectangleOnScreen(Rect rectangle, boolean immediate) {
        return false;
    }

    private int systemUiVisibility;

    public void setSystemUiVisibility(int visibility) { systemUiVisibility = visibility; }
    public int getSystemUiVisibility() { return systemUiVisibility; }
    public int getWindowSystemUiVisibility() { return 0; }
    public void setKeepScreenOn(boolean keepScreenOn) {}
    public void setSystemGestureExclusionRects(java.util.List<Rect> rects) {}
    public java.util.List<Rect> getSystemGestureExclusionRects() { return new java.util.ArrayList<>(); }
    public void setPreferKeepClearRects(java.util.List<Rect> rects) {}
    public java.util.List<Rect> getPreferKeepClearRects() { return new java.util.ArrayList<>(); }

    // ---- scrolling -------------------------------------------------------------------------------

    public final int getScrollX() { return scrollX; }
    public final int getScrollY() { return scrollY; }

    public void scrollTo(int x, int y) {
        if (scrollX != x || scrollY != y) {
            int oldX = scrollX, oldY = scrollY;
            scrollX = x;
            scrollY = y;
            onScrollChanged(scrollX, scrollY, oldX, oldY);
            invalidate();
        }
    }

    public void scrollBy(int x, int y) { scrollTo(scrollX + x, scrollY + y); }
    protected void onScrollChanged(int l, int t, int oldl, int oldt) {}
    public boolean canScrollHorizontally(int direction) { return false; }
    public boolean canScrollVertically(int direction) { return false; }

    private int overScrollMode = OVER_SCROLL_IF_CONTENT_SCROLLS, scrollIndicators;
    private boolean nestedScrollingEnabled;

    public int getOverScrollMode() { return overScrollMode; }
    public void setOverScrollMode(int mode) { overScrollMode = mode; }
    public int getScrollIndicators() { return scrollIndicators; }
    public void setScrollIndicators(int indicators) { scrollIndicators = indicators; }
    public void setScrollIndicators(int indicators, int mask) { scrollIndicators = (scrollIndicators & ~mask) | (indicators & mask); }
    public void setNestedScrollingEnabled(boolean enabled) { nestedScrollingEnabled = enabled; }
    public boolean isNestedScrollingEnabled() { return nestedScrollingEnabled; }
    public boolean startNestedScroll(int axes) { return false; }
    public void stopNestedScroll() {}
    public boolean hasNestedScrollingParent() { return false; }
    public boolean dispatchNestedScroll(int dxConsumed, int dyConsumed, int dxUnconsumed, int dyUnconsumed, int[] offsetInWindow) { return false; }
    public boolean dispatchNestedPreScroll(int dx, int dy, int[] consumed, int[] offsetInWindow) { return false; }
    public boolean dispatchNestedFling(float velocityX, float velocityY, boolean consumed) { return false; }
    public boolean dispatchNestedPreFling(float velocityX, float velocityY) { return false; }

    // ---- input -----------------------------------------------------------------------------------

    /** No touch input reaches the headless runtime; a synthetic event goes to the touch listener only. */
    public boolean dispatchTouchEvent(MotionEvent event) {
        return onTouch != null && enabled && onTouch.onTouch(this, event) || onTouchEvent(event);
    }

    public boolean onTouchEvent(MotionEvent event) {
        return false;
    }

    public boolean dispatchGenericMotionEvent(MotionEvent event) { return onGenericMotionEvent(event); }
    public boolean onGenericMotionEvent(MotionEvent event) { return false; }
    public boolean onHoverEvent(MotionEvent event) { return false; }
    public boolean dispatchCapturedPointerEvent(MotionEvent event) { return false; }
    public void cancelPendingInputEvents() {}
    public void setOnTouchListener(OnTouchListener l) { onTouch = l; }
    public void setOnHoverListener(OnHoverListener l) {}
    public void setOnGenericMotionListener(OnGenericMotionListener l) {}
    public void setOnDragListener(OnDragListener l) {}
    public PointerIcon getPointerIcon() { return null; }
    public void setPointerIcon(PointerIcon pointerIcon) {}
    public PointerIcon onResolvePointerIcon(MotionEvent event, int pointerIndex) { return null; }
    public boolean startDragAndDrop(android.content.ClipData data, DragShadowBuilder shadowBuilder, Object myLocalState, int flags) { return false; }
    public final boolean startDrag(android.content.ClipData data, DragShadowBuilder shadowBuilder, Object myLocalState, int flags) { return false; }
    public final void cancelDragAndDrop() {}
    public final void updateDragShadow(DragShadowBuilder shadowBuilder) {}

    public void setOnKeyListener(OnKeyListener l) {
        onKey = l;
    }

    /** As Android's: the key listener, then onKeyDown / onKeyUp. */
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (onKey != null && enabled && onKey.onKey(this, event.getKeyCode(), event)) return true;
        if (event.getAction() == KeyEvent.ACTION_DOWN) return onKeyDown(event.getKeyCode(), event);
        if (event.getAction() == KeyEvent.ACTION_UP) return onKeyUp(event.getKeyCode(), event);
        return false;
    }

    public boolean dispatchKeyEventPreIme(KeyEvent event) {
        return onKeyPreIme(event.getKeyCode(), event);
    }

    public boolean dispatchKeyShortcutEvent(KeyEvent event) {
        return onKeyShortcut(event.getKeyCode(), event);
    }

    public boolean onKeyPreIme(int keyCode, KeyEvent event) { return false; }
    public boolean onKeyShortcut(int keyCode, KeyEvent event) { return false; }
    public boolean onKeyMultiple(int keyCode, int repeatCount, KeyEvent event) { return false; }
    public boolean onKeyLongPress(int keyCode, KeyEvent event) { return false; }

    private static boolean isConfirmKey(int keyCode) {
        return keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER
                || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER || keyCode == KeyEvent.KEYCODE_SPACE;
    }

    /** As Android's: a confirm key on an enabled, clickable view presses it; the click is on key up. */
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (isConfirmKey(keyCode) && enabled && (isClickable() || isLongClickable())) {
            setPressed(true);
            return true;
        }
        return false;
    }

    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (isConfirmKey(keyCode) && enabled && isPressed()) {
            setPressed(false);
            return performClick();
        }
        return false;
    }

    public KeyEvent.DispatcherState getKeyDispatcherState() {
        return attachInfo == null ? null : attachInfo.keyDispatchState;
    }

    public void addOnUnhandledKeyEventListener(OnUnhandledKeyEventListener listener) {
        if (unhandledKeyListeners == null) unhandledKeyListeners = new java.util.ArrayList<>();
        unhandledKeyListeners.add(listener);
    }

    public void removeOnUnhandledKeyEventListener(OnUnhandledKeyEventListener listener) {
        if (unhandledKeyListeners != null) unhandledKeyListeners.remove(listener);
    }

    public boolean onCheckIsTextEditor() { return false; }

    public android.view.inputmethod.InputConnection onCreateInputConnection(android.view.inputmethod.EditorInfo outAttrs) {
        return null;
    }

    public boolean checkInputConnectionProxy(View view) { return false; }

    public void setPressed(boolean pressed) {
        boolean changed = pressed != isPressed();
        privateFlags = pressed ? privateFlags | PFLAG_PRESSED : privateFlags & ~PFLAG_PRESSED;
        if (changed) refreshDrawableState();
    }

    public boolean isPressed() { return (privateFlags & PFLAG_PRESSED) != 0; }

    public void setSelected(boolean selected) {
        boolean changed = selected != isSelected();
        privateFlags = selected ? privateFlags | PFLAG_SELECTED : privateFlags & ~PFLAG_SELECTED;
        if (changed) refreshDrawableState();
    }

    public boolean isSelected() { return (privateFlags & PFLAG_SELECTED) != 0; }

    public void setActivated(boolean activated) {
        boolean changed = activated != isActivated();
        privateFlags = activated ? privateFlags | PFLAG_ACTIVATED : privateFlags & ~PFLAG_ACTIVATED;
        if (changed) refreshDrawableState();
    }

    public boolean isActivated() { return (privateFlags & PFLAG_ACTIVATED) != 0; }

    public void setOnClickListener(OnClickListener l) {
        onClick = l;
    }

    public boolean hasOnClickListeners() {
        return onClick != null;
    }

    public boolean performClick() {
        if (onClick == null) return false;
        onClick.onClick(this);
        return true;
    }

    public boolean callOnClick() {
        return performClick();
    }

    public void setOnLongClickListener(OnLongClickListener l) {
        onLongClick = l;
        if (l != null) longClickable = true;
    }

    public boolean performLongClick() {
        return onLongClick != null && onLongClick.onLongClick(this);
    }

    public void setOnCreateContextMenuListener(OnCreateContextMenuListener l) {}

    public boolean performHapticFeedback(int feedbackConstant) { return false; }
    public boolean performHapticFeedback(int feedbackConstant, int flags) { return false; }
    public void playSoundEffect(int soundConstant) {}
    public void setSoundEffectsEnabled(boolean enabled) {}
    public void setHapticFeedbackEnabled(boolean enabled) {}

    public ActionMode startActionMode(ActionMode.Callback callback) { return null; }
    public ActionMode startActionMode(ActionMode.Callback callback, int type) { return null; }

    public void startAnimation(android.view.animation.Animation animation) {}
    public void clearAnimation() {}
    public android.view.animation.Animation getAnimation() { return null; }

    // ---- focus -----------------------------------------------------------------------------------

    public boolean isFocused() {
        return (privateFlags & PFLAG_FOCUSED) != 0;
    }

    public boolean hasFocus() {
        return isFocused();
    }

    public boolean hasFocusable() {
        return visibility == VISIBLE && focusable;
    }

    public boolean hasExplicitFocusable() {
        return hasFocusable();
    }

    public View findFocus() {
        return isFocused() ? this : null;
    }

    public final boolean requestFocus() {
        return requestFocus(FOCUS_DOWN);
    }

    public final boolean requestFocus(int direction) {
        return requestFocus(direction, null);
    }

    public boolean requestFocus(int direction, Rect previouslyFocusedRect) {
        return requestFocusNoSearch(direction, previouslyFocusedRect);
    }

    boolean requestFocusNoSearch(int direction, Rect previouslyFocusedRect) {
        if (!focusable || visibility != VISIBLE) return false;
        if (isFocused()) return true;
        if (attachInfo != null && attachInfo.focused != null && attachInfo.focused != this) attachInfo.focused.unFocus();
        privateFlags |= PFLAG_FOCUSED;
        if (attachInfo != null) attachInfo.focused = this;
        if (parent != null) parent.requestChildFocus(this, this);
        onFocusChanged(true, direction, previouslyFocusedRect);
        return true;
    }

    /** Loses focus without telling the parent to look for another (the next focused view already did). */
    void unFocus() {
        if (!isFocused()) return;
        privateFlags &= ~PFLAG_FOCUSED;
        if (attachInfo != null && attachInfo.focused == this) attachInfo.focused = null;
        if (parent instanceof ViewGroup) ((ViewGroup) parent).childLostFocus(this);
        onFocusChanged(false, 0, null);
    }

    public void clearFocus() {
        if (!isFocused()) return;
        unFocus();
        if (parent != null) parent.clearChildFocus(this);
    }

    public final boolean requestFocusFromTouch() {
        return requestFocus();
    }

    public boolean restoreDefaultFocus() {
        return requestFocus(FOCUS_DOWN);
    }

    protected void onFocusChanged(boolean gainFocus, int direction, Rect previouslyFocusedRect) {
        if (onFocusChange != null) onFocusChange.onFocusChange(this, gainFocus);
    }

    public View focusSearch(int direction) {
        return parent != null ? parent.focusSearch(this, direction) : null;
    }

    public void addFocusables(java.util.ArrayList<View> views, int direction) {
        addFocusables(views, direction, FOCUSABLES_TOUCH_MODE);
    }

    public void addFocusables(java.util.ArrayList<View> views, int direction, int focusableMode) {
        if (views != null && focusable && visibility == VISIBLE && enabled) views.add(this);
    }

    public java.util.ArrayList<View> getFocusables(int direction) {
        java.util.ArrayList<View> result = new java.util.ArrayList<>();
        addFocusables(result, direction);
        return result;
    }

    public boolean isInTouchMode() {
        return attachInfo != null && attachInfo.inTouchMode;
    }

    private boolean focusedByDefault, keyboardNavigationCluster;
    private int nextClusterForwardId = NO_ID;

    public void setFocusedByDefault(boolean isFocusedByDefault) { focusedByDefault = isFocusedByDefault; }
    public boolean isFocusedByDefault() { return focusedByDefault; }
    public void setKeyboardNavigationCluster(boolean isCluster) { keyboardNavigationCluster = isCluster; }
    public boolean isKeyboardNavigationCluster() { return keyboardNavigationCluster; }
    public void setNextClusterForwardId(int id) { nextClusterForwardId = id; }
    public int getNextClusterForwardId() { return nextClusterForwardId; }
    public void addKeyboardNavigationClusters(java.util.Collection<View> views, int direction) {
        if (keyboardNavigationCluster && hasFocusable()) views.add(this);
    }
    public View keyboardNavigationClusterSearch(View currentCluster, int direction) {
        return parent != null ? parent.keyboardNavigationClusterSearch(this, direction) : null;
    }

    // ---- layout direction ------------------------------------------------------------------------

    public void setLayoutDirection(int layoutDirection) {
        if (this.layoutDirection != layoutDirection) {
            this.layoutDirection = layoutDirection;
            requestLayout();
        }
    }

    /** The resolved direction: inherited from the parent, or the locale's. */
    public int getLayoutDirection() {
        switch (layoutDirection) {
            case LAYOUT_DIRECTION_RTL: return LAYOUT_DIRECTION_RTL;
            case LAYOUT_DIRECTION_LTR: return LAYOUT_DIRECTION_LTR;
            case LAYOUT_DIRECTION_LOCALE: return android.text.TextUtils.getLayoutDirectionFromLocale(java.util.Locale.getDefault());
            default:
                return parent instanceof View ? ((View) parent).getLayoutDirection()
                        : android.text.TextUtils.getLayoutDirectionFromLocale(java.util.Locale.getDefault());
        }
    }

    public int getRawLayoutDirection() { return layoutDirection; }
    public boolean isLayoutDirectionResolved() { return true; }
    public void onRtlPropertiesChanged(int layoutDirection) {}

    // ---- state -----------------------------------------------------------------------------------

    private boolean saveEnabled = true, saveFromParentEnabled = true, transientState;

    public void setSaveEnabled(boolean enabled) { saveEnabled = enabled; }
    public boolean isSaveEnabled() { return saveEnabled; }
    public void setSaveFromParentEnabled(boolean enabled) { saveFromParentEnabled = enabled; }
    public boolean isSaveFromParentEnabled() { return saveFromParentEnabled; }

    /** View state is saved as on Android (onSaveInstanceState by id), into a container that never leaves the process. */
    public void saveHierarchyState(android.util.SparseArray<android.os.Parcelable> container) {
        dispatchSaveInstanceState(container);
    }

    public void restoreHierarchyState(android.util.SparseArray<android.os.Parcelable> container) {
        dispatchRestoreInstanceState(container);
    }

    protected void dispatchSaveInstanceState(android.util.SparseArray<android.os.Parcelable> container) {
        if (id != NO_ID && saveEnabled) {
            android.os.Parcelable state = onSaveInstanceState();
            if (state != null) container.put(id, state);
        }
    }

    protected void dispatchRestoreInstanceState(android.util.SparseArray<android.os.Parcelable> container) {
        if (id != NO_ID) {
            android.os.Parcelable state = container.get(id);
            if (state != null) onRestoreInstanceState(state);
        }
    }

    protected android.os.Parcelable onSaveInstanceState() {
        return AbsSavedState.EMPTY_STATE;
    }

    protected void onRestoreInstanceState(android.os.Parcelable state) {}

    public void setHasTransientState(boolean hasTransientState) { transientState = hasTransientState; }
    public boolean hasTransientState() { return transientState; }
    public void dispatchStartTemporaryDetach() { onStartTemporaryDetach(); }
    public void dispatchFinishTemporaryDetach() { onFinishTemporaryDetach(); }
    public void onStartTemporaryDetach() {}
    public void onFinishTemporaryDetach() {}

    protected void onConfigurationChanged(android.content.res.Configuration newConfig) {}

    public void dispatchConfigurationChanged(android.content.res.Configuration newConfig) {
        onConfigurationChanged(newConfig);
    }

    public void saveAttributeDataForStyleable(Context context, int[] styleable, AttributeSet attrs,
                                              android.content.res.TypedArray t, int defStyleAttr, int defStyleRes) {}

    // ---- accessibility, autofill, content capture: no service runs (AccessibilityManager) --------

    private AccessibilityDelegate accessibilityDelegate;
    private int importantForAccessibility, accessibilityLiveRegion, importantForAutofill, importantForContentCapture,
            labelFor = NO_ID;
    private CharSequence accessibilityPaneTitle, stateDescription, tooltipText;
    private boolean accessibilityHeading, screenReaderFocusable;
    private String transitionName;
    private String[] autofillHints;
    private android.view.autofill.AutofillId autofillId;
    private android.view.contentcapture.ContentCaptureSession contentCaptureSession;

    public void setAccessibilityDelegate(AccessibilityDelegate delegate) { accessibilityDelegate = delegate; }
    public AccessibilityDelegate getAccessibilityDelegate() { return accessibilityDelegate; }
    public android.view.accessibility.AccessibilityNodeProvider getAccessibilityNodeProvider() {
        return accessibilityDelegate != null ? accessibilityDelegate.getAccessibilityNodeProvider(this) : null;
    }
    public CharSequence getAccessibilityClassName() { return View.class.getName(); }
    public void setImportantForAccessibility(int mode) { importantForAccessibility = mode; }
    public int getImportantForAccessibility() { return importantForAccessibility; }
    public boolean isImportantForAccessibility() { return importantForAccessibility != IMPORTANT_FOR_ACCESSIBILITY_NO && importantForAccessibility != IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS; }
    public void setAccessibilityLiveRegion(int mode) { accessibilityLiveRegion = mode; }
    public int getAccessibilityLiveRegion() { return accessibilityLiveRegion; }
    public void setAccessibilityPaneTitle(CharSequence title) { accessibilityPaneTitle = title; }
    public CharSequence getAccessibilityPaneTitle() { return accessibilityPaneTitle; }
    public void setAccessibilityHeading(boolean isHeading) { accessibilityHeading = isHeading; }
    public boolean isAccessibilityHeading() { return accessibilityHeading; }
    public void setScreenReaderFocusable(boolean screenReaderFocusable) { this.screenReaderFocusable = screenReaderFocusable; }
    public boolean isScreenReaderFocusable() { return screenReaderFocusable; }
    public void setStateDescription(CharSequence stateDescription) { this.stateDescription = stateDescription; }
    public CharSequence getStateDescription() { return stateDescription; }
    public void setLabelFor(int id) { labelFor = id; }
    public int getLabelFor() { return labelFor; }
    public void setTooltipText(CharSequence tooltipText) { this.tooltipText = tooltipText; }
    public CharSequence getTooltipText() { return tooltipText; }
    public void setTransitionName(String transitionName) { this.transitionName = transitionName; }
    public String getTransitionName() { return transitionName; }
    public void sendAccessibilityEvent(int eventType) {}
    public void sendAccessibilityEventUnchecked(android.view.accessibility.AccessibilityEvent event) {}
    public void announceForAccessibility(CharSequence text) {}
    public void onInitializeAccessibilityEvent(android.view.accessibility.AccessibilityEvent event) {}
    public void onPopulateAccessibilityEvent(android.view.accessibility.AccessibilityEvent event) {}
    public boolean dispatchPopulateAccessibilityEvent(android.view.accessibility.AccessibilityEvent event) { return false; }
    public void onInitializeAccessibilityNodeInfo(android.view.accessibility.AccessibilityNodeInfo info) {}
    public android.view.accessibility.AccessibilityNodeInfo createAccessibilityNodeInfo() {
        throw org.csweb.compat.Unsupported.of("accessibility node info");
    }

    public boolean performAccessibilityAction(int action, android.os.Bundle arguments) {
        return accessibilityDelegate != null ? accessibilityDelegate.performAccessibilityAction(this, action, arguments)
                : performAccessibilityActionInternal(action, arguments);
    }

    boolean performAccessibilityActionInternal(int action, android.os.Bundle arguments) {
        if (action == 0x10 /* ACTION_CLICK */ && isClickable()) return performClick();
        return false;
    }

    public void setAutofillHints(String... autofillHints) { this.autofillHints = autofillHints; }
    public String[] getAutofillHints() { return autofillHints; }
    public void setImportantForAutofill(int mode) { importantForAutofill = mode; }
    public int getImportantForAutofill() { return importantForAutofill; }
    public final boolean isImportantForAutofill() { return false; }
    public android.view.autofill.AutofillId getAutofillId() {
        if (autofillId == null) autofillId = android.view.autofill.AutofillId.cswebNext();
        return autofillId;
    }
    public void setAutofillId(android.view.autofill.AutofillId id) { autofillId = id; }
    public int getAutofillType() { return AUTOFILL_TYPE_NONE; }
    public void setImportantForContentCapture(int mode) { importantForContentCapture = mode; }
    public final int getImportantForContentCapture() { return importantForContentCapture; }
    public final boolean isImportantForContentCapture() { return false; }
    public final android.view.contentcapture.ContentCaptureSession getContentCaptureSession() { return contentCaptureSession; }
    public final void setContentCaptureSession(android.view.contentcapture.ContentCaptureSession session) { contentCaptureSession = session; }
    public void setContentSensitivity(int mode) {}
    public void onProvideStructure(ViewStructure structure) {}
    public void onProvideAutofillStructure(ViewStructure structure, int flags) {}
    public void onProvideVirtualStructure(ViewStructure structure) {}
    public void dispatchProvideStructure(ViewStructure structure) {}
    public void dispatchProvideAutofillStructure(ViewStructure structure, int flags) {}
    public void setViewTranslationCallback(android.view.translation.ViewTranslationCallback callback) {}
    public void clearViewTranslationCallback() {}
    public String[] getReceiveContentMimeTypes() { return null; }
    public void setOnReceiveContentListener(String[] mimeTypes, OnReceiveContentListener listener) {}
    public ContentInfo performReceiveContent(ContentInfo payload) { return payload; }
    public ContentInfo onReceiveContent(ContentInfo payload) { return payload; }

    /** No back gestures reach the runtime: Back is the native app's (it closes the dialog). */
    public final android.window.OnBackInvokedDispatcher findOnBackInvokedDispatcher() {
        return null;
    }

    // ---- lookup ----------------------------------------------------------------------------------

    public final <T extends View> T findViewById(int id) {
        if (id == NO_ID) return null;
        return findViewTraversal(id);
    }

    public final <T extends View> T requireViewById(int id) {
        T view = findViewById(id);
        if (view == null) throw new IllegalArgumentException("ID does not reference a View inside this View");
        return view;
    }

    public final <T extends View> T findViewWithTag(Object tag) {
        if (tag == null) return null;
        return findViewWithTagTraversal(tag);
    }

    @SuppressWarnings("unchecked")
    <T extends View> T findViewTraversal(int id) {
        return id == this.id ? (T) this : null;
    }

    @SuppressWarnings("unchecked")
    <T extends View> T findViewWithTagTraversal(Object tag) {
        return tag.equals(this.tag) ? (T) this : null;
    }

    @Override
    public String toString() {
        return getClass().getName() + "{" + Integer.toHexString(System.identityHashCode(this)) + " " + left + "," + top + "-" + right + "," + bottom
                + (id != NO_ID ? " #" + Integer.toHexString(id) : "") + "}";
    }
}
