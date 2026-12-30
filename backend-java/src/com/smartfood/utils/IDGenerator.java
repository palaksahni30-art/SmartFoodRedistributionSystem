package com.smartfood.utils;

import java.util.HashMap;
import java.util.Map;

public class IDGenerator {
    private final Map<String, Integer> counters = new HashMap<>();

    public synchronized String generateID(String prefix) {
        int nextVal = counters.getOrDefault(prefix, 0) + 1;
        counters.put(prefix, nextVal);
        return String.format("%s%03d", prefix, nextVal);
    }

    public synchronized void reset() {
        counters.clear();
    }
}
