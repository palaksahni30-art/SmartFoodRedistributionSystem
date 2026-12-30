package com.smartfood.models;

import com.smartfood.interfaces.Trackable;

public class Delivery implements Trackable {
    private String deliveryID;
    private String donationID;
    private String receiverID;
    private String volunteerID;
    private double qty;
    private DeliveryStatus status;
    private int pickupTime;
    private int completionTime;

    public Delivery() {
        this.status = DeliveryStatus.ASSIGNED;
    }

    public Delivery(String deliveryID, String donationID, String receiverID,
                    String volunteerID, double qty, int pickupTime, int completionTime) {
        setDeliveryID(deliveryID);
        setDonationID(donationID);
        setReceiverID(receiverID);
        setVolunteerID(volunteerID);
        setQty(qty);
        this.status = DeliveryStatus.ASSIGNED;
        setPickupTime(pickupTime);
        setCompletionTime(completionTime);
    }

    public String getDeliveryID() {
        return deliveryID;
    }

    public void setDeliveryID(String deliveryID) {
        if (deliveryID == null || deliveryID.trim().isEmpty()) {
            throw new IllegalArgumentException("Delivery ID cannot be empty.");
        }
        this.deliveryID = deliveryID.trim();
    }

    public String getDonationID() {
        return donationID;
    }

    public void setDonationID(String donationID) {
        if (donationID == null || donationID.trim().isEmpty()) {
            throw new IllegalArgumentException("Donation ID cannot be empty.");
        }
        this.donationID = donationID.trim();
    }

    public String getReceiverID() {
        return receiverID;
    }

    public void setReceiverID(String receiverID) {
        if (receiverID == null || receiverID.trim().isEmpty()) {
            throw new IllegalArgumentException("Receiver ID cannot be empty.");
        }
        this.receiverID = receiverID.trim();
    }

    public String getVolunteerID() {
        return volunteerID;
    }

    public void setVolunteerID(String volunteerID) {
        if (volunteerID == null || volunteerID.trim().isEmpty()) {
            throw new IllegalArgumentException("Volunteer ID cannot be empty.");
        }
        this.volunteerID = volunteerID.trim();
    }

    public double getQty() {
        return qty;
    }

    public void setQty(double qty) {
        if (qty <= 0) {
            throw new IllegalArgumentException("Delivery quantity must be positive.");
        }
        this.qty = qty;
    }

    public DeliveryStatus getStatus() {
        return status;
    }

    public void setStatus(DeliveryStatus status) {
        this.status = status != null ? status : DeliveryStatus.ASSIGNED;
    }

    public int getPickupTime() {
        return pickupTime;
    }

    public void setPickupTime(int pickupTime) {
        this.pickupTime = pickupTime;
    }

    public int getCompletionTime() {
        return completionTime;
    }

    public void setCompletionTime(int completionTime) {
        this.completionTime = completionTime;
    }

    @Override
    public String getTrackingID() {
        return deliveryID;
    }

    @Override
    public String getStatusString() {
        return status != null ? status.toDisplayString() : "UNKNOWN";
    }

    @Override
    public String getCurrentLocationId() {
        return "";
    }
}
