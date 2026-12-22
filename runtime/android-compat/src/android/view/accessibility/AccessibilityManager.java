// SPDX-License-Identifier: GPL-3.0-or-later
// Accessibility services do not run in the runtime: the manager says so (disabled, no services), and
// listeners are kept but never told of a change.
package android.view.accessibility;

public final class AccessibilityManager {
    public static final int FLAG_CONTENT_ICONS = 1, FLAG_CONTENT_TEXT = 2, FLAG_CONTENT_CONTROLS = 4;

    public interface AccessibilityStateChangeListener {
        void onAccessibilityStateChanged(boolean enabled);
    }

    public interface TouchExplorationStateChangeListener {
        void onTouchExplorationStateChanged(boolean enabled);
    }

    public interface AccessibilityServicesStateChangeListener {
        void onAccessibilityServicesStateChanged(AccessibilityManager manager);
    }

    private static final AccessibilityManager INSTANCE = new AccessibilityManager();

    private AccessibilityManager() {}

    /** The runtime's (Context.ACCESSIBILITY_SERVICE). */
    public static AccessibilityManager csweb() {
        return INSTANCE;
    }

    public boolean isEnabled() { return false; }
    public boolean isTouchExplorationEnabled() { return false; }
    public boolean isRequestFromAccessibilityTool() { return false; }
    public java.util.List<Object> getInstalledAccessibilityServiceList() { return new java.util.ArrayList<>(); }
    public java.util.List<Object> getEnabledAccessibilityServiceList(int feedbackTypeFlags) { return new java.util.ArrayList<>(); }
    public int getRecommendedTimeoutMillis(int originalTimeout, int uiContentFlags) { return originalTimeout; }
    public void sendAccessibilityEvent(AccessibilityEvent event) {}
    public void interrupt() {}
    public boolean addAccessibilityStateChangeListener(AccessibilityStateChangeListener listener) { return true; }
    public boolean removeAccessibilityStateChangeListener(AccessibilityStateChangeListener listener) { return true; }
    public boolean addTouchExplorationStateChangeListener(TouchExplorationStateChangeListener listener) { return true; }
    public boolean removeTouchExplorationStateChangeListener(TouchExplorationStateChangeListener listener) { return true; }
    public void addAccessibilityServicesStateChangeListener(AccessibilityServicesStateChangeListener listener) {}
    public boolean removeAccessibilityServicesStateChangeListener(AccessibilityServicesStateChangeListener listener) { return true; }
}
