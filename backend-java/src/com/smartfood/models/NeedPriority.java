package com.smartfood.models;

public enum NeedPriority {
    NORMAL(1, "Normal"),
    HIGH(2, "High"),
    EMERGENCY(3, "Emergency");

    private final int value;
    private final String text;

    NeedPriority(int value, String text) {
        this.value = value;
        this.text = text;
    }

    public int getValue() {
        return value;
    }

    public String getText() {
        return text;
    }

    public static NeedPriority fromInt(int val) {
        for (NeedPriority p : values()) {
            if (p.value == val) {
                return p;
            }
        }
        return NORMAL;
    }
}
