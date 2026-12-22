// SPDX-License-Identifier: GPL-3.0-or-later
package android.content;

import java.util.ArrayList;
import java.util.List;

public class ClipData {
    public static class Item {
        private final CharSequence text;
        private final android.net.Uri uri;

        public Item(CharSequence text) {
            this.text = text;
            this.uri = null;
        }

        public Item(android.net.Uri uri) {
            this.text = null;
            this.uri = uri;
        }

        public android.net.Uri getUri() {
            return uri;
        }

        public CharSequence getText() {
            return text;
        }

        public CharSequence coerceToText(Context context) {
            return text != null ? text : uri != null ? uri.toString() : "";
        }
    }

    private final CharSequence label;
    private final ClipDescription description;
    private final List<Item> items = new ArrayList<>();

    public ClipData(CharSequence label, String[] mimeTypes, Item item) {
        this(new ClipDescription(label, mimeTypes), item);
    }

    public ClipData(ClipDescription description, Item item) {
        this.description = description;
        this.label = description.getLabel();
        items.add(item);
    }

    public ClipDescription getDescription() {
        return description;
    }

    public static ClipData newPlainText(CharSequence label, CharSequence text) {
        return new ClipData(label, new String[] {"text/plain"}, new Item(text));
    }

    public void addItem(Item item) {
        items.add(item);
    }

    public int getItemCount() {
        return items.size();
    }

    public Item getItemAt(int index) {
        return items.get(index);
    }

    /** The label (ClipDescription.getLabel on Android). */
    public CharSequence cswebLabel() {
        return label;
    }
}
