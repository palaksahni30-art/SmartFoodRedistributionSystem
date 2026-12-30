package com.smartfood.datastructures;

import java.util.ArrayList;
import java.util.List;

public class DonationExpiryMinHeap {

    public static class DonationHeapNode {
        public int expiryTime;
        public String donationID;
        public int insertionOrder;

        public DonationHeapNode(int expiryTime, String donationID, int insertionOrder) {
            this.expiryTime = expiryTime;
            this.donationID = donationID;
            this.insertionOrder = insertionOrder;
        }

        public DonationHeapNode copy() {
            return new DonationHeapNode(this.expiryTime, this.donationID, this.insertionOrder);
        }
    }

    private final List<DonationHeapNode> heap;
    private int orderCounter;

    public DonationExpiryMinHeap() {
        this.heap = new ArrayList<>();
        this.orderCounter = 0;
    }

    private boolean hasHigherPriority(DonationHeapNode a, DonationHeapNode b) {
        if (a.expiryTime != b.expiryTime) {
            return a.expiryTime < b.expiryTime;
        }
        return a.insertionOrder < b.insertionOrder;
    }

    private void heapifyUp(int index) {
        while (index > 0) {
            int parent = (index - 1) / 2;
            if (hasHigherPriority(heap.get(index), heap.get(parent))) {
                DonationHeapNode temp = heap.get(index);
                heap.set(index, heap.get(parent));
                heap.set(parent, temp);
                index = parent;
            } else {
                break;
            }
        }
    }

    private void heapifyDown(int index) {
        int n = heap.size();
        while (true) {
            int smallest = index;
            int left = 2 * index + 1;
            int right = 2 * index + 2;

            if (left < n && hasHigherPriority(heap.get(left), heap.get(smallest))) {
                smallest = left;
            }
            if (right < n && hasHigherPriority(heap.get(right), heap.get(smallest))) {
                smallest = right;
            }
            if (smallest != index) {
                DonationHeapNode temp = heap.get(index);
                heap.set(index, heap.get(smallest));
                heap.set(smallest, temp);
                index = smallest;
            } else {
                break;
            }
        }
    }

    public synchronized void push(int expiry, String id) {
        DonationHeapNode node = new DonationHeapNode(expiry, id, orderCounter++);
        heap.add(node);
        heapifyUp(heap.size() - 1);
    }

    public synchronized DonationHeapNode peek() {
        if (heap.isEmpty()) {
            return null;
        }
        return heap.get(0);
    }

    public synchronized DonationHeapNode pop() {
        if (heap.isEmpty()) {
            return null;
        }
        DonationHeapNode result = heap.get(0);
        DonationHeapNode last = heap.remove(heap.size() - 1);
        if (!heap.isEmpty()) {
            heap.set(0, last);
            heapifyDown(0);
        }
        return result;
    }

    public synchronized boolean empty() {
        return heap.isEmpty();
    }

    public synchronized int size() {
        return heap.size();
    }

    public synchronized void clear() {
        heap.clear();
        orderCounter = 0;
    }

    public synchronized List<DonationHeapNode> toVector() {
        List<DonationHeapNode> copy = new ArrayList<>(heap.size());
        for (DonationHeapNode node : heap) {
            copy.add(node.copy());
        }
        return copy;
    }

    public synchronized DonationExpiryMinHeap makeCopy() {
        DonationExpiryMinHeap cloned = new DonationExpiryMinHeap();
        for (DonationHeapNode node : this.heap) {
            cloned.heap.add(node.copy());
        }
        cloned.orderCounter = this.orderCounter;
        return cloned;
    }
}
