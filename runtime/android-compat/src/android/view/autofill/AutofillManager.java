// SPDX-License-Identifier: GPL-3.0-or-later
// Signatures follow the Android SDK (android.view.autofill.AutofillManager). The TV app has no autofill
// service: the manager is disabled, and what views tell it changes nothing, as on a device without one.
package android.view.autofill;

public final class AutofillManager {
    private static final AutofillManager HEADLESS = new AutofillManager();

    private AutofillManager() {}

    /** Context.AUTOFILL_MANAGER_SERVICE (not part of Android's API). */
    public static AutofillManager csweb() {
        return HEADLESS;
    }

    public boolean isEnabled() { return false; }
    public boolean isAutofillSupported() { return false; }
    public boolean hasEnabledAutofillServices() { return false; }
    public void cancel() {}
    public void commit() {}
    public void disableAutofillServices() {}
    public void notifyValueChanged(android.view.View view) {}
    public void notifyValueChanged(android.view.View view, int virtualId, AutofillValue value) {}
    public void notifyViewEntered(android.view.View view) {}
    public void notifyViewEntered(android.view.View view, int virtualId, android.graphics.Rect absBounds) {}
    public void notifyViewExited(android.view.View view) {}
    public void notifyViewExited(android.view.View view, int virtualId) {}
    public void notifyViewVisibilityChanged(android.view.View view, boolean isVisible) {}
    public void notifyViewVisibilityChanged(android.view.View view, int virtualId, boolean isVisible) {}
    public void notifyViewClicked(android.view.View view) {}
    public void notifyViewClicked(android.view.View view, int virtualId) {}
    public void requestAutofill(android.view.View view) {}
    public void requestAutofill(android.view.View view, int virtualId, android.graphics.Rect absBounds) {}
    public void registerCallback(AutofillCallback callback) {}
    public void unregisterCallback(AutofillCallback callback) {}

    public abstract static class AutofillCallback {
        public static final int EVENT_INPUT_SHOWN = 1, EVENT_INPUT_HIDDEN = 2, EVENT_INPUT_UNAVAILABLE = 3;

        public void onAutofillEvent(android.view.View view, int event) {}

        public void onAutofillEvent(android.view.View view, int virtualId, int event) {}
    }
}
