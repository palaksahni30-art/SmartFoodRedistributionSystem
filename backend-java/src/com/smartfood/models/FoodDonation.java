package com.smartfood.models;

import com.smartfood.interfaces.Trackable;

public class FoodDonation implements Trackable {
    private String donationID;
    private String donorID;
    private String foodType;
    private double totalQty;
    private double remainingQty;
    private int expiryTime;
    private boolean readyToEat;
    private DonationStatus status;
    private boolean inWaitingQueue;

    public FoodDonation() {
        this.status = DonationStatus.AVAILABLE;
        this.inWaitingQueue = false;
    }

    public FoodDonation(String donationID, String donorID, String foodType,
                        double totalQty, int expiryTime, boolean readyToEat) {
        setDonationID(donationID);
        setDonorID(donorID);
        setFoodType(foodType);
        setTotalQty(totalQty);
        this.remainingQty = totalQty;
        setExpiryTime(expiryTime);
        this.readyToEat = readyToEat;
        this.status = DonationStatus.AVAILABLE;
        this.inWaitingQueue = false;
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

    public String getDonorID() {
        return donorID;
    }

    public void setDonorID(String donorID) {
        if (donorID == null || donorID.trim().isEmpty()) {
            throw new IllegalArgumentException("Donor ID cannot be empty.");
        }
        this.donorID = donorID.trim();
    }

    public String getFoodType() {
        return foodType;
    }

    public void setFoodType(String foodType) {
        if (foodType == null || foodType.trim().isEmpty()) {
            throw new IllegalArgumentException("Food type cannot be empty.");
        }
        this.foodType = foodType.trim().toLowerCase();
    }

    public double getTotalQty() {
        return totalQty;
    }

    public void setTotalQty(double totalQty) {
        if (totalQty <= 0) {
            throw new IllegalArgumentException("Total quantity must be greater than zero.");
        }
        this.totalQty = totalQty;
    }

    public double getRemainingQty() {
        return remainingQty;
    }

    public void setRemainingQty(double remainingQty) {
        this.remainingQty = Math.max(0.0, remainingQty);
    }

    public void deductQuantity(double qty) {
        this.remainingQty = Math.max(0.0, this.remainingQty - qty);
    }

    public int getExpiryTime() {
        return expiryTime;
    }

    public void setExpiryTime(int expiryTime) {
        this.expiryTime = expiryTime;
    }

    public boolean isReadyToEat() {
        return readyToEat;
    }

    public void setReadyToEat(boolean readyToEat) {
        this.readyToEat = readyToEat;
    }

    public DonationStatus getStatus() {
        return status;
    }

    public void setStatus(DonationStatus status) {
        this.status = status != null ? status : DonationStatus.AVAILABLE;
    }

    public boolean isInWaitingQueue() {
        return inWaitingQueue;
    }

    public void setInWaitingQueue(boolean inWaitingQueue) {
        this.inWaitingQueue = inWaitingQueue;
    }

    @Override
    public String getTrackingID() {
        return donationID;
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
