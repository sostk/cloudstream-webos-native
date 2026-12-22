// SPDX-License-Identifier: GPL-3.0-or-later
package android.content;

public class IntentFilter {
    private final java.util.List<String> actions = new java.util.ArrayList<>();
    private final java.util.List<String> categories = new java.util.ArrayList<>();

    public IntentFilter() {}

    public IntentFilter(String action) {
        addAction(action);
    }

    public final void addAction(String action) {
        if (!actions.contains(action)) actions.add(action);
    }

    public final int countActions() { return actions.size(); }
    public final String getAction(int index) { return actions.get(index); }
    public final boolean hasAction(String action) { return actions.contains(action); }
    public final void addCategory(String category) { if (!categories.contains(category)) categories.add(category); }
}
