// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

public interface ViewParent {
    ViewParent getParent();

    void requestChildFocus(View child, View focused);
}
