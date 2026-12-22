// SPDX-License-Identifier: GPL-3.0-or-later
// A string-keyed map of values, the part of android.os.Bundle plugin UI code uses (fragment arguments,
// lifecycle signatures). No parceling: nothing leaves the process. Getters follow Android: a missing
// key or a value of another type gives the default.
package android.os;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public final class Bundle {
    private final Map<String, Object> values = new LinkedHashMap<>();

    public Bundle() {}

    public Bundle(int capacity) {}

    public Bundle(ClassLoader loader) {
        classLoader = loader;
    }

    public Bundle(Bundle other) {
        if (other != null) values.putAll(other.values);
    }

    public int size() { return values.size(); }
    public boolean isEmpty() { return values.isEmpty(); }
    public boolean containsKey(String key) { return values.containsKey(key); }
    public Set<String> keySet() { return values.keySet(); }
    public void remove(String key) { values.remove(key); }
    public void clear() { values.clear(); }
    public void putAll(Bundle other) { values.putAll(other.values); }
    public Object get(String key) { return values.get(key); }

    public void putString(String key, String value) { values.put(key, value); }
    public void putInt(String key, int value) { values.put(key, value); }
    public void putLong(String key, long value) { values.put(key, value); }
    public void putBoolean(String key, boolean value) { values.put(key, value); }
    public void putFloat(String key, float value) { values.put(key, value); }
    public void putDouble(String key, double value) { values.put(key, value); }
    public void putBundle(String key, Bundle value) { values.put(key, value); }
    public void putCharSequence(String key, CharSequence value) { values.put(key, value); }

    public String getString(String key) { return get(key, String.class, null); }
    public String getString(String key, String defaultValue) {
        String s = getString(key);
        return s == null ? defaultValue : s;
    }
    public CharSequence getCharSequence(String key) { return get(key, CharSequence.class, null); }

    public void putSize(String key, android.util.Size value) { values.put(key, value); }

    public void putSizeF(String key, android.util.SizeF value) { values.put(key, value); }

    public android.util.Size getSize(String key) { return get(key, android.util.Size.class, null); }

    public android.util.SizeF getSizeF(String key) { return get(key, android.util.SizeF.class, null); }
    public Bundle getBundle(String key) { return get(key, Bundle.class, null); }
    public int getInt(String key) { return getInt(key, 0); }
    public int getInt(String key, int defaultValue) { return get(key, Integer.class, defaultValue); }
    public long getLong(String key) { return getLong(key, 0L); }
    public long getLong(String key, long defaultValue) { return get(key, Long.class, defaultValue); }
    public boolean getBoolean(String key) { return getBoolean(key, false); }
    public boolean getBoolean(String key, boolean defaultValue) { return get(key, Boolean.class, defaultValue); }
    public float getFloat(String key) { return getFloat(key, 0f); }
    public float getFloat(String key, float defaultValue) { return get(key, Float.class, defaultValue); }
    public double getDouble(String key) { return getDouble(key, 0d); }
    public double getDouble(String key, double defaultValue) { return get(key, Double.class, defaultValue); }

    // Kept as given: a Bundle here never leaves the process (Parcelable), so nothing is copied or marshalled.
    public static final Bundle EMPTY = new Bundle();
    private ClassLoader classLoader;
    public void setClassLoader(ClassLoader loader) { classLoader = loader; }
    public ClassLoader getClassLoader() { return classLoader; }
    public void putChar(String key, char value) { values.put(key, value); }
    public char getChar(String key, char defaultValue) { return get(key, Character.class, defaultValue); }
    public char getChar(String key) { return getChar(key, (char) 0); }
    public void putBooleanArray(String key, boolean[] value) { values.put(key, value); }
    @SuppressWarnings("unchecked") public boolean[] getBooleanArray(String key) { return get(key, boolean[].class, null); }
    public void putCharArray(String key, char[] value) { values.put(key, value); }
    @SuppressWarnings("unchecked") public char[] getCharArray(String key) { return get(key, char[].class, null); }
    public void putDoubleArray(String key, double[] value) { values.put(key, value); }
    @SuppressWarnings("unchecked") public double[] getDoubleArray(String key) { return get(key, double[].class, null); }
    public void putFloatArray(String key, float[] value) { values.put(key, value); }
    @SuppressWarnings("unchecked") public float[] getFloatArray(String key) { return get(key, float[].class, null); }
    public void putIntArray(String key, int[] value) { values.put(key, value); }
    @SuppressWarnings("unchecked") public int[] getIntArray(String key) { return get(key, int[].class, null); }
    public void putLongArray(String key, long[] value) { values.put(key, value); }
    @SuppressWarnings("unchecked") public long[] getLongArray(String key) { return get(key, long[].class, null); }
    public void putStringArray(String key, String[] value) { values.put(key, value); }
    @SuppressWarnings("unchecked") public String[] getStringArray(String key) { return get(key, String[].class, null); }
    public void putCharSequenceArray(String key, CharSequence[] value) { values.put(key, value); }
    @SuppressWarnings("unchecked") public CharSequence[] getCharSequenceArray(String key) { return get(key, CharSequence[].class, null); }
    public void putParcelableArray(String key, Parcelable[] value) { values.put(key, value); }
    @SuppressWarnings("unchecked") public Parcelable[] getParcelableArray(String key) { return get(key, Parcelable[].class, null); }
    public void putParcelable(String key, Parcelable value) { values.put(key, value); }
    @SuppressWarnings("unchecked") public <T extends Parcelable> T getParcelable(String key) { return (T) get(key, Parcelable.class, null); }
    public void putSerializable(String key, java.io.Serializable value) { values.put(key, value); }
        public void putIntegerArrayList(String key, java.util.ArrayList<Integer> value) { values.put(key, value); }
    @SuppressWarnings("unchecked") public java.util.ArrayList<Integer> getIntegerArrayList(String key) { return (java.util.ArrayList<Integer>) get(key, java.util.ArrayList.class, null); }
    public void putStringArrayList(String key, java.util.ArrayList<String> value) { values.put(key, value); }
    @SuppressWarnings("unchecked") public java.util.ArrayList<String> getStringArrayList(String key) { return (java.util.ArrayList<String>) get(key, java.util.ArrayList.class, null); }
    public void putCharSequenceArrayList(String key, java.util.ArrayList<CharSequence> value) { values.put(key, value); }
    @SuppressWarnings("unchecked") public java.util.ArrayList<CharSequence> getCharSequenceArrayList(String key) { return (java.util.ArrayList<CharSequence>) get(key, java.util.ArrayList.class, null); }
    @SuppressWarnings("unchecked") public <T extends Parcelable> java.util.ArrayList<T> getParcelableArrayList(String key) { return (java.util.ArrayList<T>) get(key, java.util.ArrayList.class, null); }
    public void putParcelableArrayList(String key, java.util.ArrayList<? extends Parcelable> value) { values.put(key, value); }
    @SuppressWarnings("unchecked") public <T extends Parcelable> T getParcelable(String key, Class<T> clazz) { return get(key, clazz, null); }
    public java.io.Serializable getSerializable(String key) { return get(key, java.io.Serializable.class, null); }
    public <T extends java.io.Serializable> T getSerializable(String key, Class<T> clazz) { return get(key, clazz, null); }

    private <T> T get(String key, Class<T> type, T defaultValue) {
        Object v = values.get(key);
        return type.isInstance(v) ? type.cast(v) : defaultValue;
    }

    @Override
    public String toString() {
        return "Bundle" + values;
    }
}
