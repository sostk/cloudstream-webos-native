// SPDX-License-Identifier: GPL-3.0-or-later
// Signatures follow the Android SDK (android.os.PersistableBundle): a map of simple values.
package android.os;

public final class PersistableBundle {
    public static final PersistableBundle EMPTY = new PersistableBundle();
    private final java.util.Map<String, Object> map = new java.util.LinkedHashMap<>();

    public PersistableBundle() {}

    public PersistableBundle(PersistableBundle b) {
        map.putAll(b.map);
    }

    public int size() { return map.size(); }
    public boolean isEmpty() { return map.isEmpty(); }
    public boolean containsKey(String key) { return map.containsKey(key); }
    public java.util.Set<String> keySet() { return map.keySet(); }
    public Object get(String key) { return map.get(key); }
    public void remove(String key) { map.remove(key); }
    public void putString(String key, String value) { map.put(key, value); }
    public String getString(String key) { Object o = map.get(key); return o instanceof String ? (String) o : null; }
    public void putInt(String key, int value) { map.put(key, value); }
    public int getInt(String key) { return getInt(key, 0); }
    public int getInt(String key, int def) { Object o = map.get(key); return o instanceof Integer ? (Integer) o : def; }
    public void putLong(String key, long value) { map.put(key, value); }
    public long getLong(String key) { Object o = map.get(key); return o instanceof Long ? (Long) o : 0L; }
    public void putBoolean(String key, boolean value) { map.put(key, value); }
    public boolean getBoolean(String key) { Object o = map.get(key); return o instanceof Boolean && (Boolean) o; }
    public void putDouble(String key, double value) { map.put(key, value); }
    public double getDouble(String key) { Object o = map.get(key); return o instanceof Double ? (Double) o : 0.0; }
}
