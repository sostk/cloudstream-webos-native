// SPDX-License-Identifier: GPL-3.0-or-later
// Type only: there is no translation service in the runtime.
package android.view.translation;

public interface ViewTranslationCallback {
    boolean onShowTranslation(android.view.View view);

    boolean onHideTranslation(android.view.View view);

    boolean onClearTranslation(android.view.View view);
}
