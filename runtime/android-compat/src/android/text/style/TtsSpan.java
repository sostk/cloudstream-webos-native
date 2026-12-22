// SPDX-License-Identifier: GPL-3.0-or-later
// Signatures follow the Android SDK (android.text.style).
package android.text.style;

/** Text-to-speech hints (the TV app does not speak plugin text): kept with their type and arguments. */
public class TtsSpan {
    public static final String TYPE_VERBATIM = "android.type.verbatim", ARG_VERBATIM = "android.arg.verbatim";
    private final String type;
    private final android.os.PersistableBundle args;

    public TtsSpan(String type, android.os.PersistableBundle args) {
        this.type = type;
        this.args = args;
    }

    public String getType() { return type; }
    public android.os.PersistableBundle getArgs() { return args; }

    public static class VerbatimBuilder {
        private final String verbatim;

        public VerbatimBuilder(String verbatim) {
            this.verbatim = verbatim;
        }

        public TtsSpan build() {
            android.os.PersistableBundle b = new android.os.PersistableBundle();
            b.putString(ARG_VERBATIM, verbatim);
            return new TtsSpan(TYPE_VERBATIM, b);
        }
    }
}
