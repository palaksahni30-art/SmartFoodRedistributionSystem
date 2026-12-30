package com.smartfood.models;

public enum DeliveryStatus {
    ASSIGNED,
    PICKED_UP,
    DELIVERED;

    public String toDisplayString() {
        switch (this) {
            case ASSIGNED: return "ASSIGNED";
            case PICKED_UP: return "PICKED UP";
            case DELIVERED: return "DELIVERED";
            default: return "UNKNOWN";
        }
    }
}
