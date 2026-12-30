package com.smartfood.services;

import com.smartfood.datastructures.DonationExpiryMinHeap;
import com.smartfood.datastructures.EventMinHeap;
import com.smartfood.models.*;

import java.util.ArrayList;
import java.util.List;

public class SimulationService {

    private final NetworkState state;
    private final AllocationService allocationService;

    public SimulationService(NetworkState state, AllocationService allocationService) {
        this.state = state;
        this.allocationService = allocationService;
    }

    public synchronized List<String> processEventsUntil(int targetTime) {
        List<String> producedEvents = new ArrayList<>();

        while (true) {
            boolean hasDeliveryEvent = !state.eventHeap.empty();
            boolean hasExpiryEvent = !state.donationExpiryHeap.empty();

            DonationExpiryMinHeap.DonationHeapNode nextExpiry = state.donationExpiryHeap.peek();
            EventMinHeap.SimulationEvent nextDelivery = state.eventHeap.peek();

            boolean deliveryReady = hasDeliveryEvent && nextDelivery.eventTime <= targetTime;
            boolean expiryReady = hasExpiryEvent && nextExpiry.expiryTime <= targetTime;

            if (!deliveryReady && !expiryReady) {
                break;
            }

            if (deliveryReady && (!expiryReady || nextDelivery.eventTime <= nextExpiry.expiryTime)) {
                EventMinHeap.SimulationEvent event = state.eventHeap.pop();

                if (event.eventTime > state.simulationClock.getNow()) {
                    state.simulationClock.advanceBy(event.eventTime - state.simulationClock.getNow());
                }

                Delivery delivery = state.deliveryStore.find(event.deliveryID);
                if (delivery == null) {
                    continue;
                }

                if (event.eventType == EventMinHeap.EventType.PICKUP_EVENT) {
                    if (delivery.getStatus() == DeliveryStatus.ASSIGNED) {
                        delivery.setStatus(DeliveryStatus.PICKED_UP);
                        String logMsg = "Delivery " + delivery.getDeliveryID() + " picked up.";
                        state.logEvent(logMsg);

                        String eventMsg = "[EVENT] Delivery " + delivery.getDeliveryID() + " has been PICKED UP!";
                        producedEvents.add(eventMsg);
                    }
                } else if (event.eventType == EventMinHeap.EventType.DELIVERY_EVENT) {
                    if (delivery.getStatus() == DeliveryStatus.PICKED_UP) {
                        delivery.setStatus(DeliveryStatus.DELIVERED);
                        state.totalKgDelivered += delivery.getQty();

                        String logMsg = "Delivery " + delivery.getDeliveryID() + " delivered.";
                        state.logEvent(logMsg);

                        Volunteer volunteer = state.volunteerStore.find(delivery.getVolunteerID());
                        Receiver receiver = state.receiverStore.find(delivery.getReceiverID());

                        if (volunteer != null && receiver != null) {
                            volunteer.setCurrentLocation(receiver.getLocationId());
                        }

                        String eventMsg = "[EVENT] Delivery " + delivery.getDeliveryID() + " has been DELIVERED!";
                        producedEvents.add(eventMsg);

                        if (state.autoMatchEnabled) {
                            WaitingPassResult passRes = allocationService.runWaitingQueuePass("delivery " + delivery.getDeliveryID() + " completed");
                            for (CreatedDeliveryTrace dTrace : passRes.deliveriesCreated) {
                                producedEvents.add("[AUTO-MATCH] Created delivery " + dTrace.deliveryID +
                                        " for donation " + dTrace.donationID + " (" +
                                        NetworkState.formatKg(dTrace.qty) + " kg to " + dTrace.receiverID +
                                        " by " + dTrace.volunteerID + ").");
                            }
                        }
                    }
                }
            } else {
                DonationExpiryMinHeap.DonationHeapNode expiryNode = state.donationExpiryHeap.pop();

                if (expiryNode.expiryTime > state.simulationClock.getNow()) {
                    state.simulationClock.advanceBy(expiryNode.expiryTime - state.simulationClock.getNow());
                }

                FoodDonation donation = state.donationStore.find(expiryNode.donationID);
                if (donation != null &&
                        donation.getRemainingQty() > 0 &&
                        donation.getStatus() != DonationStatus.FULLY_ALLOCATED &&
                        donation.getStatus() != DonationStatus.EXPIRED) {

                    donation.setStatus(DonationStatus.EXPIRED);
                    state.totalKgWasted += donation.getRemainingQty();

                    String logMsg = "Donation " + donation.getDonationID() +
                            " expired. Wasted quantity: " +
                            NetworkState.formatKg(donation.getRemainingQty()) + " kg.";
                    state.logEvent(logMsg);

                    String eventMsg = "[EXPIRY EVENT] Donation " + donation.getDonationID() +
                            " has EXPIRED! (Wasted: " +
                            NetworkState.formatKg(donation.getRemainingQty()) + " kg)";
                    producedEvents.add(eventMsg);
                }
            }
        }

        int remainingMinutes = targetTime - state.simulationClock.getNow();
        if (remainingMinutes > 0) {
            state.simulationClock.advanceBy(remainingMinutes);
        }

        return producedEvents;
    }

    public synchronized List<String> advanceToNextEvent() {
        List<String> allEvents = new ArrayList<>();

        while (true) {
            int nextTime = -1;

            if (!state.eventHeap.empty()) {
                nextTime = state.eventHeap.peek().eventTime;
            }

            DonationExpiryMinHeap.DonationHeapNode nextExpiry = state.donationExpiryHeap.peek();
            if (nextExpiry != null) {
                if (nextTime == -1 || nextExpiry.expiryTime < nextTime) {
                    nextTime = nextExpiry.expiryTime;
                }
            }

            if (nextTime == -1) {
                break;
            }

            int targetTime = Math.max(nextTime, state.simulationClock.getNow());
            List<String> evs = processEventsUntil(targetTime);
            allEvents.addAll(evs);

            if (!allEvents.isEmpty()) {
                break;
            }

            if (state.eventHeap.empty() && state.donationExpiryHeap.empty()) {
                break;
            }
        }

        return allEvents;
    }
}
