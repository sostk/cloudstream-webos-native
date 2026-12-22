// SPDX-License-Identifier: GPL-3.0-or-later
// Generated from the calls AndroidX and Compose make (headless: nothing is drawn); see docs/runtime/compose.md.
package android.view.textclassifier;

public class TextSelection {
    public int getSelectionEndIndex() { return 0; }
    public int getSelectionStartIndex() { return 0; }
    public android.view.textclassifier.TextClassification getTextClassification() { return null; }
    public TextSelection() {}

    public static class Request {
        public Request() {}

        public static class Builder {
            public Builder(java.lang.CharSequence p0, int p1, int p2) {}
            public android.view.textclassifier.TextSelection.Request build() { return null; }
            public android.view.textclassifier.TextSelection.Request.Builder setDefaultLocales(android.os.LocaleList p0) { return this; }
            public android.view.textclassifier.TextSelection.Request.Builder setIncludeTextClassification(boolean p0) { return this; }
            public Builder() {}
        }
    }
}
