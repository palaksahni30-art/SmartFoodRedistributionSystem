package com.smartfood.datastructures;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class RecordStore<T> {

    public static class Node<T> {
        public String key;
        public T value;
        public Node<T> next;

        public Node(String key, T value, Node<T> next) {
            this.key = key;
            this.value = value;
            this.next = next;
        }
    }

    public static class BucketEntry {
        public int index;
        public int chainLength;
        public List<String> keys;

        public BucketEntry(int index, int chainLength, List<String> keys) {
            this.index = index;
            this.chainLength = chainLength;
            this.keys = keys;
        }
    }

    public static class BucketInfo {
        public int size;
        public int bucketCount;
        public double loadFactor;
        public List<BucketEntry> buckets;

        public BucketInfo(int size, int bucketCount, double loadFactor, List<BucketEntry> buckets) {
            this.size = size;
            this.bucketCount = bucketCount;
            this.loadFactor = loadFactor;
            this.buckets = buckets;
        }
    }

    @SuppressWarnings("unchecked")
    private Node<T>[] buckets;
    private final int initialBucketCount;
    private int count;
    private final double maxLoadFactor;

    @SuppressWarnings("unchecked")
    public RecordStore(int initialBuckets, double maxLoad) {
        this.initialBucketCount = Math.max(1, initialBuckets);
        this.maxLoadFactor = maxLoad > 0 ? maxLoad : 0.75;
        this.buckets = (Node<T>[]) new Node[this.initialBucketCount];
        this.count = 0;
    }

    public RecordStore() {
        this(16, 0.75);
    }

    private int hashKey(String key, int mod) {
        long h = 0;
        for (int i = 0; i < key.length(); i++) {
            h = h * 31L + (int) key.charAt(i);
        }
        int hash = (int) (h % mod);
        if (hash < 0) {
            hash += mod;
        }
        return hash;
    }

    @SuppressWarnings("unchecked")
    private void rehash(int newBucketCount) {
        Node<T>[] newBuckets = (Node<T>[]) new Node[newBucketCount];
        for (int i = 0; i < buckets.length; i++) {
            Node<T> curr = buckets[i];
            while (curr != null) {
                Node<T> nextNode = curr.next;
                int newIdx = hashKey(curr.key, newBucketCount);
                curr.next = newBuckets[newIdx];
                newBuckets[newIdx] = curr;
                curr = nextNode;
            }
        }
        this.buckets = newBuckets;
    }

    public synchronized boolean insert(String id, T record) {
        if (id == null) return false;
        int idx = hashKey(id, buckets.length);
        Node<T> curr = buckets[idx];
        while (curr != null) {
            if (curr.key.equals(id)) {
                return false;
            }
            curr = curr.next;
        }

        if (((double) (count + 1)) / buckets.length > maxLoadFactor) {
            rehash(buckets.length * 2);
            idx = hashKey(id, buckets.length);
        }

        Node<T> newNode = new Node<>(id, record, buckets[idx]);
        buckets[idx] = newNode;
        count++;
        return true;
    }

    public synchronized T find(String id) {
        if (id == null) return null;
        int idx = hashKey(id, buckets.length);
        Node<T> curr = buckets[idx];
        while (curr != null) {
            if (curr.key.equals(id)) {
                return curr.value;
            }
            curr = curr.next;
        }
        return null;
    }

    public synchronized boolean update(String id, T record) {
        if (id == null) return false;
        int idx = hashKey(id, buckets.length);
        Node<T> curr = buckets[idx];
        while (curr != null) {
            if (curr.key.equals(id)) {
                curr.value = record;
                return true;
            }
            curr = curr.next;
        }
        return false;
    }

    public synchronized boolean remove(String id) {
        if (id == null) return false;
        int idx = hashKey(id, buckets.length);
        Node<T> curr = buckets[idx];
        Node<T> prev = null;
        while (curr != null) {
            if (curr.key.equals(id)) {
                if (prev == null) {
                    buckets[idx] = curr.next;
                } else {
                    prev.next = curr.next;
                }
                count--;
                return true;
            }
            prev = curr;
            curr = curr.next;
        }
        return false;
    }

    public synchronized boolean contains(String id) {
        return find(id) != null;
    }

    public synchronized int size() {
        return count;
    }

    @SuppressWarnings("unchecked")
    public synchronized void clear() {
        buckets = (Node<T>[]) new Node[initialBucketCount];
        count = 0;
    }

    private static class KeyValueEntry<V> implements Comparable<KeyValueEntry<V>> {
        final String key;
        final V value;

        KeyValueEntry(String key, V value) {
            this.key = key;
            this.value = value;
        }

        @Override
        public int compareTo(KeyValueEntry<V> other) {
            return this.key.compareTo(other.key);
        }
    }

    public synchronized List<T> getAll() {
        List<KeyValueEntry<T>> sortedItems = new ArrayList<>(count);
        for (int i = 0; i < buckets.length; i++) {
            Node<T> curr = buckets[i];
            while (curr != null) {
                sortedItems.add(new KeyValueEntry<>(curr.key, curr.value));
                curr = curr.next;
            }
        }
        Collections.sort(sortedItems);

        List<T> result = new ArrayList<>(sortedItems.size());
        for (KeyValueEntry<T> entry : sortedItems) {
            result.add(entry.value);
        }
        return result;
    }

    public synchronized BucketInfo bucketInfo() {
        List<BucketEntry> bucketEntries = new ArrayList<>();
        for (int i = 0; i < buckets.length; i++) {
            if (buckets[i] != null) {
                List<String> keys = new ArrayList<>();
                Node<T> curr = buckets[i];
                while (curr != null) {
                    keys.add(curr.key);
                    curr = curr.next;
                }
                Collections.sort(keys);
                bucketEntries.add(new BucketEntry(i, keys.size(), keys));
            }
        }
        double load = buckets.length > 0 ? ((double) count) / buckets.length : 0.0;
        return new BucketInfo(count, buckets.length, load, bucketEntries);
    }
}
