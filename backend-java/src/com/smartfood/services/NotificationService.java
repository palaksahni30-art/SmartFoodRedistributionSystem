package com.smartfood.services;

import com.smartfood.interfaces.Notifiable;

public class NotificationService implements Notifiable {

    private final NetworkState state;

    public NotificationService(NetworkState state) {
        this.state = state;
    }

    @Override
    public void onEvent(String message) {
        state.logEvent(message);
    }

    @Override
    public void onDeliveryStatusChanged(String deliveryID, String oldStatus, String newStatus) {
        state.logEvent(String.format("Delivery %s transitioned from %s to %s", deliveryID, oldStatus, newStatus));
    }

    @Override
    public void onDonationExpired(String donationID, double wastedKg) {
        state.logEvent(String.format("Alert: Donation %s expired! Wasted: %s kg", donationID, NetworkState.formatKg(wastedKg)));
    }
}
