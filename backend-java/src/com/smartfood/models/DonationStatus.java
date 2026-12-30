package com.smartfood.models;

public enum DonationStatus {
    AVAILABLE,
    WAITING,
    PARTIALLY_ALLOCATED,
    FULLY_ALLOCATED,
    EXPIRED;

    public String toDisplayString() {
        switch (this) {
            case AVAILABLE: return "AVAILABLE";
            case WAITING: return "WAITING";
            case PARTIALLY_ALLOCATED: return "PARTIALLY ALLOCATED";
            case FULLY_ALLOCATED: return "FULLY ALLOCATED";
            case EXPIRED: return "EXPIRED";
            default: return "UNKNOWN";
        }
    }
}
