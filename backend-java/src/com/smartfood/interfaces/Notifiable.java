package com.smartfood.interfaces;

public interface Notifiable {
    void onEvent(String message);
    void onDeliveryStatusChanged(String deliveryID, String oldStatus, String newStatus);
    void onDonationExpired(String donationID, double wastedKg);
}
