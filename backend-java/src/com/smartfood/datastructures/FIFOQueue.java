package com.smartfood.datastructures;

import java.util.ArrayList;
import java.util.List;

public class FIFOQueue<T> {

    private static class Node<T> {
        T data;
        Node<T> next;

        Node(T data, Node<T> next) {
            this.data = data;
            this.next = next;
        }
    }

    private Node<T> head;
    private Node<T> tail;
    private int count;

    public FIFOQueue() {
        this.head = null;
        this.tail = null;
        this.count = 0;
    }

    public synchronized void enqueue(T val) {
        Node<T> newNode = new Node<>(val, null);
        if (tail == null) {
            head = newNode;
            tail = newNode;
        } else {
            tail.next = newNode;
            tail = newNode;
        }
        count++;
    }

    public synchronized T dequeue() {
        if (head == null) {
            return null;
        }
        T data = head.data;
        head = head.next;
        if (head == null) {
            tail = null;
        }
        count--;
        return data;
    }

    public synchronized T front() {
        if (head == null) {
            return null;
        }
        return head.data;
    }

    public synchronized boolean empty() {
        return count == 0;
    }

    public synchronized int size() {
        return count;
    }

    public synchronized void clear() {
        head = null;
        tail = null;
        count = 0;
    }

    public synchronized List<T> toVector() {
        List<T> items = new ArrayList<>(count);
        Node<T> curr = head;
        while (curr != null) {
            items.add(curr.data);
            curr = curr.next;
        }
        return items;
    }
}
