// SPDX-License-Identifier: GPL-3.0-or-later
package android.util;

/** Android's SparseLongArray: keys kept sorted, so keyAt/valueAt go in key order, as on Android. */
public class SparseLongArray implements Cloneable {
    private int[] keys;
    private long[] values;
    private int size;

    public SparseLongArray() {
        this(10);
    }

    public SparseLongArray(int initialCapacity) {
        int n = Math.max(initialCapacity, 1);
        keys = new int[n];
        values = new long[n];
    }

    @Override
    public SparseLongArray clone() {
        try {
            SparseLongArray c = (SparseLongArray) super.clone();
            c.keys = keys.clone();
            c.values = values.clone();
            return c;
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e);
        }
    }

    public int size() { return size; }

    public int indexOfKey(int key) { return java.util.Arrays.binarySearch(keys, 0, size, key); }

    public int indexOfValue(long value) {
        for (int i = 0; i < size; i++) if (values[i] == value) return i;
        return -1;
    }

    public boolean contains(int key) { return indexOfKey(key) >= 0; }

    public long get(int key) { return get(key, 0); }

    public long get(int key, long valueIfKeyNotFound) {
        int i = indexOfKey(key);
        return i < 0 ? valueIfKeyNotFound : values[i];
    }

    public int keyAt(int index) { return keys[index]; }

    public long valueAt(int index) { return values[index]; }

    public void setValueAt(int index, long value) { values[index] = value; }

    public void put(int key, long value) {
        int i = indexOfKey(key);
        if (i >= 0) {
            values[i] = value;
            return;
        }
        i = ~i;
        if (size == keys.length) {
            int n = size * 2;
            keys = java.util.Arrays.copyOf(keys, n);
            values = java.util.Arrays.copyOf(values, n);
        }
        System.arraycopy(keys, i, keys, i + 1, size - i);
        System.arraycopy(values, i, values, i + 1, size - i);
        keys[i] = key;
        values[i] = value;
        size++;
    }

    public void append(int key, long value) { put(key, value); }

    public void removeAt(int index) {
        System.arraycopy(keys, index + 1, keys, index, size - index - 1);
        System.arraycopy(values, index + 1, values, index, size - index - 1);
        size--;
        
    }

    public void delete(int key) {
        int i = indexOfKey(key);
        if (i >= 0) removeAt(i);
    }

    public void remove(int key) { delete(key); }

    public void clear() {
        
        size = 0;
    }

    @Override
    public String toString() {
        StringBuilder b = new StringBuilder("{");
        for (int i = 0; i < size; i++) b.append(i == 0 ? "" : ", ").append(keys[i]).append('=').append(values[i]);
        return b.append('}').toString();
    }
}
