package com.smartfood.services;

import com.smartfood.models.*;

import java.util.List;

public class FeasibilityService {

    private final NetworkState state;

    public FeasibilityService(NetworkState state) {
        this.state = state;
    }

    public static int calculateTravelTime(double distanceKm) {
        if (distanceKm < 0) {
            return -1;
        }
        double timeHours = distanceKm / NetworkState.VOLUNTEER_SPEED;
        double timeMinutes = timeHours * 60.0;
        return (int) Math.ceil(timeMinutes);
    }

    public FeasibilityAssessment assessVolunteerFeasibility(FoodDonation donation, Receiver receiver) {
        FeasibilityAssessment assessment = new FeasibilityAssessment();

        Donor donor = state.donorStore.find(donation.getDonorID());
        if (donor == null) {
            assessment.status = FeasibilityStatus.NO_ROUTE;
            assessment.reason = "Donor record not found.";
            return assessment;
        }

        int currentTime = state.simulationClock.getNow();

        if (currentTime >= donation.getExpiryTime() || donation.getStatus() == DonationStatus.EXPIRED) {
            assessment.status = FeasibilityStatus.EXPIRES_BEFORE_PICKUP;
            assessment.reason = "Food will expire before the volunteer reaches the donor for pickup.";
            return assessment;
        }

        double deliveryDistance = state.locationGraph.shortestDistance(donor.getLocationId(), receiver.getLocationId());
        if (deliveryDistance < 0) {
            assessment.status = FeasibilityStatus.NO_ROUTE;
            assessment.reason = "No route available between donor (" + donor.getLocationId() + ") and receiver (" + receiver.getLocationId() + ").";
            return assessment;
        }

        int deliveryTime = calculateTravelTime(deliveryDistance);
        List<Volunteer> volunteers = state.volunteerStore.getAll();
        if (volunteers.isEmpty()) {
            assessment.status = FeasibilityStatus.NO_AVAILABLE_VOLUNTEER;
            assessment.reason = "No volunteers registered in the network.";
            return assessment;
        }

        String bestVolunteerID = "";
        int minimumTravelTime = Integer.MAX_VALUE;
        int bestPickupTime = 0;

        int availableCount = 0;
        int routedCount = 0;
        boolean anyPickupBeforeExpiry = false;

        for (Volunteer volunteer : volunteers) {
            if (volunteer.getFreeAt() > currentTime) {
                continue;
            }
            availableCount++;

            double pickupDistance = state.locationGraph.shortestDistance(volunteer.getCurrentLocation(), donor.getLocationId());
            if (pickupDistance < 0) {
                continue;
            }
            routedCount++;

            int pickupTime = calculateTravelTime(pickupDistance);
            int totalTime = pickupTime + deliveryTime;

            int reachDonorTime = currentTime + pickupTime;
            int deliveryCompletionTime = currentTime + totalTime;

            if (reachDonorTime <= donation.getExpiryTime()) {
                anyPickupBeforeExpiry = true;
            }

            if (deliveryCompletionTime <= donation.getExpiryTime()) {
                if (totalTime < minimumTravelTime) {
                    minimumTravelTime = totalTime;
                    bestVolunteerID = volunteer.getVolunteerID();
                    bestPickupTime = pickupTime;
                }
            }
        }

        if (!bestVolunteerID.isEmpty()) {
            assessment.status = FeasibilityStatus.FEASIBLE;
            assessment.volunteerID = bestVolunteerID;
            assessment.totalTravelMinutes = minimumTravelTime;
            assessment.pickupMinutes = bestPickupTime;
            assessment.deliveryMinutes = deliveryTime;
            assessment.reason = "Delivery is feasible.";
            return assessment;
        }

        if (availableCount == 0) {
            assessment.status = FeasibilityStatus.NO_AVAILABLE_VOLUNTEER;
            assessment.reason = "No volunteer currently available (all volunteers are busy).";
            return assessment;
        }

        if (routedCount == 0) {
            assessment.status = FeasibilityStatus.NO_ROUTE;
            assessment.reason = "No route available between available volunteers and donor.";
            return assessment;
        }

        if (!anyPickupBeforeExpiry) {
            assessment.status = FeasibilityStatus.EXPIRES_BEFORE_PICKUP;
            assessment.reason = "Food will expire before the volunteer reaches the donor for pickup.";
            return assessment;
        } else {
            assessment.status = FeasibilityStatus.EXPIRES_DURING_DELIVERY;
            assessment.reason = "Food will expire before reaching the receiver. The delivery cannot be completed within the food's expiry time.";
            return assessment;
        }
    }

    // Overloaded method: returns feasibility assessment
    public FeasibilityAssessment findFeasibleVolunteer(FoodDonation donation, Receiver receiver) {
        return assessVolunteerFeasibility(donation, receiver);
    }

    // Overloaded method: returns volunteer ID and populates travel minutes
    public String findFeasibleVolunteer(FoodDonation donation, Receiver receiver, int[] totalTravelMinutesOut) {
        FeasibilityAssessment assessment = assessVolunteerFeasibility(donation, receiver);
        if (assessment.status == FeasibilityStatus.FEASIBLE) {
            if (totalTravelMinutesOut != null && totalTravelMinutesOut.length > 0) {
                totalTravelMinutesOut[0] = assessment.totalTravelMinutes;
            }
            return assessment.volunteerID;
        }
        if (totalTravelMinutesOut != null && totalTravelMinutesOut.length > 0) {
            totalTravelMinutesOut[0] = 0;
        }
        return "";
    }
}
