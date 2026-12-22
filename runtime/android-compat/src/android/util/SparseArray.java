// SPDX-License-Identifier: GPL-3.0-or-later
package android.util;

/** Android's SparseArray: keys kept sorted, so keyAt/valueAt go in key order, as on Android. */
public class SparseArray<E> implements Cloneable {
    private int[] keys;
    private Object[] values;
    private int size;

    public SparseArray() {
        this(10);
    }

    public SparseArray(int initialCapacity) {
        int n = Math.max(initialCapacity, 1);
        keys = new int[n];
        values = new Object[n];
    }

    @Override
    @SuppressWarnings("unchecked") public SparseArray<E> clone() {
        try {
            SparseArray<E> c = (SparseArray<E>) super.clone();
            c.keys = keys.clone();
            c.values = values.clone();
            return c;
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e);
        }
    }

    public int size() { return size; }

    public int indexOfKey(int key) { return java.util.Arrays.binarySearch(keys, 0, size, key); }

    public int indexOfValue(E value) {
        for (int i = 0; i < size; i++) if (values[i] == value) return i;
        return -1;
    }

    public boolean contains(int key) { return indexOfKey(key) >= 0; }

    public E get(int key) { return get(key, null); }

    @SuppressWarnings("unchecked") public E get(int key, E valueIfKeyNotFound) {
        int i = indexOfKey(key);
        return i < 0 ? valueIfKeyNotFound : (E) values[i];
    }

    public int keyAt(int index) { return keys[index]; }

    @SuppressWarnings("unchecked") public E valueAt(int index) { return (E) values[index]; }

    public void setValueAt(int index, E value) { values[index] = value; }

    public void put(int key, E value) {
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

    public void append(int key, E value) { put(key, value); }

    public void removeAt(int index) {
        System.arraycopy(keys, index + 1, keys, index, size - index - 1);
        System.arraycopy(values, index + 1, values, index, size - index - 1);
        size--;
        values[size] = null;
    }

    public void delete(int key) {
        int i = indexOfKey(key);
        if (i >= 0) removeAt(i);
    }

    public void remove(int key) { delete(key); }

    public void clear() {
        java.util.Arrays.fill(values, 0, size, null);
        size = 0;
    }

    @Override
    public String toString() {
        StringBuilder b = new StringBuilder("{");
        for (int i = 0; i < size; i++) b.append(i == 0 ? "" : ", ").append(keys[i]).append('=').append(values[i]);
        return b.append('}').toString();
    }
}
