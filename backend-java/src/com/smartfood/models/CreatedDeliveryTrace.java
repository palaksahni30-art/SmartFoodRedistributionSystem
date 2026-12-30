package com.smartfood.models;

public class CreatedDeliveryTrace {
    public boolean created = false;
    public String deliveryID = "";
    public String donationID = "";
    public String receiverID = "";
    public String receiverName = "";
    public String volunteerID = "";
    public double qty = 0.0;
    public int pickupTime = 0;
    public String pickupTimeFormatted = "";
    public int completionTime = 0;
    public String completionTimeFormatted = "";

    public CreatedDeliveryTrace() {
    }
}
