package com.smartfood.datastructures;

import java.util.ArrayList;
import java.util.List;

public class EventMinHeap {

    public enum EventType {
        PICKUP_EVENT,
        DELIVERY_EVENT
    }

    public static class SimulationEvent {
        public int eventTime;
        public String deliveryID;
        public EventType eventType;
        public int insertionOrder;

        public SimulationEvent(int eventTime, String deliveryID, EventType eventType, int insertionOrder) {
            this.eventTime = eventTime;
            this.deliveryID = deliveryID;
            this.eventType = eventType;
            this.insertionOrder = insertionOrder;
        }

        public SimulationEvent copy() {
            return new SimulationEvent(this.eventTime, this.deliveryID, this.eventType, this.insertionOrder);
        }
    }

    private final List<SimulationEvent> heap;
    private int nextOrder;

    public EventMinHeap() {
        this.heap = new ArrayList<>();
        this.nextOrder = 0;
    }

    private boolean hasHigherPriority(SimulationEvent a, SimulationEvent b) {
        if (a.eventTime != b.eventTime) {
            return a.eventTime < b.eventTime;
        }
        return a.insertionOrder < b.insertionOrder;
    }

    private void heapifyUp(int index) {
        while (index > 0) {
            int parent = (index - 1) / 2;
            if (hasHigherPriority(heap.get(index), heap.get(parent))) {
                SimulationEvent temp = heap.get(index);
                heap.set(index, heap.get(parent));
                heap.set(parent, temp);
                index = parent;
            } else {
                break;
            }
        }
    }

    private void heapifyDown(int index) {
        int size = heap.size();
        while (true) {
            int smallest = index;
            int left = 2 * index + 1;
            int right = 2 * index + 2;

            if (left < size && hasHigherPriority(heap.get(left), heap.get(smallest))) {
                smallest = left;
            }
            if (right < size && hasHigherPriority(heap.get(right), heap.get(smallest))) {
                smallest = right;
            }
            if (smallest != index) {
                SimulationEvent temp = heap.get(index);
                heap.set(index, heap.get(smallest));
                heap.set(smallest, temp);
                index = smallest;
            } else {
                break;
            }
        }
    }

    public synchronized void push(int eventTime, String deliveryID, EventType type) {
        SimulationEvent ev = new SimulationEvent(eventTime, deliveryID, type, nextOrder++);
        heap.add(ev);
        heapifyUp(heap.size() - 1);
    }

    public synchronized void push(SimulationEvent event) {
        event.insertionOrder = nextOrder++;
        heap.add(event);
        heapifyUp(heap.size() - 1);
    }

    public synchronized boolean empty() {
        return heap.isEmpty();
    }

    public synchronized int size() {
        return heap.size();
    }

    public synchronized SimulationEvent peek() {
        if (heap.isEmpty()) {
            return null;
        }
        return heap.get(0);
    }

    public synchronized SimulationEvent pop() {
        if (heap.isEmpty()) {
            return null;
        }
        SimulationEvent result = heap.get(0);
        SimulationEvent last = heap.remove(heap.size() - 1);
        if (!heap.isEmpty()) {
            heap.set(0, last);
            heapifyDown(0);
        }
        return result;
    }

    public synchronized void clear() {
        heap.clear();
        nextOrder = 0;
    }

    public synchronized List<SimulationEvent> toVector() {
        List<SimulationEvent> copy = new ArrayList<>(heap.size());
        for (SimulationEvent ev : heap) {
            copy.add(ev.copy());
        }
        return copy;
    }
}
