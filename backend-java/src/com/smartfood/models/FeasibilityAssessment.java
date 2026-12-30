package com.smartfood.models;

public class FeasibilityAssessment {
    public FeasibilityStatus status = FeasibilityStatus.NO_AVAILABLE_VOLUNTEER;
    public String volunteerID = "";
    public int totalTravelMinutes = 0;
    public int pickupMinutes = 0;
    public int deliveryMinutes = 0;
    public String reason = "";

    public FeasibilityAssessment() {
    }

    public FeasibilityAssessment(FeasibilityStatus status, String reason) {
        this.status = status;
        this.reason = reason;
    }
}
