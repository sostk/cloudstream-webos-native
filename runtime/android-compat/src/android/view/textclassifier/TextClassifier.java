// SPDX-License-Identifier: GPL-3.0-or-later
// Signatures follow the Android SDK (android.view.textclassifier.TextClassifier). The runtime has no
// text classification: NO_OP is the classifier every TextView has, and its queries are unsupported.
package android.view.textclassifier;

public interface TextClassifier {
    TextClassifier NO_OP = new TextClassifier() {};

    default TextClassification classifyText(TextClassification.Request request) {
        throw org.csweb.compat.Unsupported.of("text classification");
    }

    default TextSelection suggestSelection(TextSelection.Request request) {
        throw org.csweb.compat.Unsupported.of("text classification");
    }

    default boolean isDestroyed() {
        return false;
    }

    default void destroy() {}
}
