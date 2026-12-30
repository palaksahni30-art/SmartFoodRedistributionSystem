package com.smartfood.services;

import com.smartfood.datastructures.DonationExpiryMinHeap;
import com.smartfood.datastructures.EventMinHeap;
import com.smartfood.models.*;
import com.smartfood.utils.Clock;

import java.util.ArrayList;
import java.util.List;

public class AllocationService {

    private final NetworkState state;
    private final FeasibilityService feasibilityService;

    public AllocationService(NetworkState state, FeasibilityService feasibilityService) {
        this.state = state;
        this.feasibilityService = feasibilityService;
    }

    public ScoreBreakdown calculateReceiverScoreBreakdown(
            Receiver receiver,
            double donationQty,
            double distanceKm,
            double maxDistanceKm) {

        double priorityScore = (receiver.getNeedPriority().getValue() - 1) / 2.0;
        double quantityFit = Math.min(receiver.getRemainingNeedQty(), donationQty) / donationQty;

        double closenessScore = 0.0;
        if (maxDistanceKm > 0) {
            closenessScore = 1.0 - (distanceKm / maxDistanceKm);
            closenessScore = Math.max(0.0, closenessScore);
        } else if (distanceKm == 0) {
            closenessScore = 1.0;
        }

        double finalScore = (0.40 * priorityScore) + (0.35 * quantityFit) + (0.25 * closenessScore);
        return new ScoreBreakdown(priorityScore, quantityFit, closenessScore, finalScore);
    }

    private static class CandidateHolder {
        Receiver receiver;
        double distance;
        String volunteerID;
        int totalTravelMinutes;

        CandidateHolder(Receiver receiver, double distance, String volunteerID, int totalTravelMinutes) {
            this.receiver = receiver;
            this.distance = distance;
            this.volunteerID = volunteerID;
            this.totalTravelMinutes = totalTravelMinutes;
        }
    }

    public Receiver selectBestReceiverWithTrace(
            FoodDonation donation,
            List<ReceiverCandidateTrace> candidatesTrace,
            List<SkippedReceiverTrace> skippedTrace,
            double[] selectedScoreOut) {

        candidatesTrace.clear();
        skippedTrace.clear();
        if (selectedScoreOut != null && selectedScoreOut.length > 0) {
            selectedScoreOut[0] = -1.0;
        }

        Donor donor = state.donorStore.find(donation.getDonorID());
        if (donor == null) {
            return null;
        }

        List<CandidateHolder> candidates = new ArrayList<>();
        double maxDistance = 0.0;

        List<Receiver> receivers = state.receiverStore.getAll();
        for (Receiver receiver : receivers) {
            double allocationQty = Math.min(donation.getRemainingQty(), receiver.getRemainingNeedQty());

            if (allocationQty < NetworkState.MIN_FOOD_QTY) {
                skippedTrace.add(new SkippedReceiverTrace(
                        receiver.getReceiverID(),
                        receiver.getName(),
                        receiver.getReceiverType(),
                        "below minimum quantity"
                ));
                continue;
            }

            if (!receiver.canAccept(donation.getFoodType(), allocationQty, donation.isReadyToEat())) {
                String reason = "food type mismatch";
                if (donation.getFoodType().equalsIgnoreCase(receiver.getFoodType()) &&
                        "Street Spot".equals(receiver.getReceiverType()) &&
                        !donation.isReadyToEat()) {
                    reason = "requires ready-to-eat food";
                }
                skippedTrace.add(new SkippedReceiverTrace(
                        receiver.getReceiverID(),
                        receiver.getName(),
                        receiver.getReceiverType(),
                        reason
                ));
                continue;
            }

            double distance = state.locationGraph.shortestDistance(donor.getLocationId(), receiver.getLocationId());
            if (distance < 0) {
                skippedTrace.add(new SkippedReceiverTrace(
                        receiver.getReceiverID(),
                        receiver.getName(),
                        receiver.getReceiverType(),
                        "no route"
                ));
                continue;
            }

            FeasibilityAssessment assessment = feasibilityService.assessVolunteerFeasibility(donation, receiver);
            if (assessment.status != FeasibilityStatus.FEASIBLE) {
                skippedTrace.add(new SkippedReceiverTrace(
                        receiver.getReceiverID(),
                        receiver.getName(),
                        receiver.getReceiverType(),
                        assessment.reason
                ));
                continue;
            }

            candidates.add(new CandidateHolder(receiver, distance, assessment.volunteerID, assessment.totalTravelMinutes));
            maxDistance = Math.max(maxDistance, distance);
        }

        if (candidates.isEmpty()) {
            return null;
        }

        Receiver bestReceiver = null;
        double highestScore = -1.0;

        for (CandidateHolder cand : candidates) {
            ScoreBreakdown breakdown = calculateReceiverScoreBreakdown(
                    cand.receiver,
                    donation.getRemainingQty(),
                    cand.distance,
                    maxDistance
            );

            candidatesTrace.add(new ReceiverCandidateTrace(
                    cand.receiver.getReceiverID(),
                    cand.receiver.getName(),
                    cand.receiver.getReceiverType(),
                    cand.receiver.getLocationId(),
                    cand.distance,
                    cand.volunteerID,
                    cand.totalTravelMinutes,
                    breakdown
            ));

            if (breakdown.finalScore > highestScore) {
                highestScore = breakdown.finalScore;
                bestReceiver = cand.receiver;
            }
        }

        if (selectedScoreOut != null && selectedScoreOut.length > 0) {
            selectedScoreOut[0] = highestScore;
        }
        return bestReceiver;
    }

    public synchronized AllocationResult allocateDonationById(String donationID) {
        AllocationResult result = new AllocationResult();
        result.donationID = donationID;

        FoodDonation donation = state.donationStore.find(donationID);
        if (donation == null) {
            result.message = "Donation '" + donationID + "' was not found.";
            return result;
        }

        result.donorID = donation.getDonorID();
        result.foodType = donation.getFoodType();
        result.initialQty = donation.getRemainingQty();
        result.leftoverQty = donation.getRemainingQty();
        result.status = donation.getStatus().toDisplayString();

        if (state.simulationClock.getNow() >= donation.getExpiryTime() ||
                donation.getStatus() == DonationStatus.EXPIRED) {
            donation.setStatus(DonationStatus.EXPIRED);
            result.status = "EXPIRED";
            result.message = "Donation " + donationID + " has expired and cannot be allocated.";
            return result;
        }

        if (donation.getStatus() == DonationStatus.FULLY_ALLOCATED ||
                donation.getStatus() == DonationStatus.FULLY_ALLOCATED ||
                donation.getRemainingQty() < NetworkState.MIN_FOOD_QTY) {
            result.message = "Donation " + donationID + " has less than " +
                    NetworkState.formatKg(NetworkState.MIN_FOOD_QTY) + " kg remaining.";
            return result;
        }

        Donor donor = state.donorStore.find(donation.getDonorID());
        if (donor == null) {
            result.message = "Donor record for donation " + donationID + " was not found.";
            return result;
        }

        result.eligible = true;
        int roundNumber = 0;

        while (donation.getRemainingQty() >= NetworkState.MIN_FOOD_QTY) {
            roundNumber++;
            AllocationRoundTrace round = new AllocationRoundTrace();
            round.roundNumber = roundNumber;
            round.remainingDonationQty = donation.getRemainingQty();

            double[] selectedScore = new double[]{-1.0};
            Receiver receiver = selectBestReceiverWithTrace(
                    donation,
                    round.candidates,
                    round.skipped,
                    selectedScore
            );

            round.selectedScore = selectedScore[0];
            round.winnerScore = round.selectedScore;

            if (receiver == null) {
                String noteMsg = "No eligible receiver available.";
                boolean hasCaseA = false;
                boolean hasCaseB = false;
                boolean hasNoVol = false;

                for (SkippedReceiverTrace sk : round.skipped) {
                    if (sk.reason.contains("Food will expire before the volunteer reaches")) {
                        hasCaseA = true;
                    } else if (sk.reason.contains("Food will expire before reaching the receiver")) {
                        hasCaseB = true;
                    } else if (sk.reason.contains("No available volunteer") ||
                            sk.reason.contains("No volunteer currently available")) {
                        hasNoVol = true;
                    }
                }

                if (hasCaseA && !hasCaseB) {
                    noteMsg = "Food will expire before the volunteer reaches the donor for pickup.";
                } else if (hasCaseB && !hasCaseA) {
                    noteMsg = "Food will expire before reaching the receiver. The delivery cannot be completed within the food's expiry time.";
                } else if (hasCaseA && hasCaseB) {
                    noteMsg = "Food will expire before pickup or delivery can be completed within the food's expiry time.";
                } else if (hasNoVol) {
                    noteMsg = "No available volunteer can accept deliveries at this time.";
                } else if (!round.skipped.isEmpty()) {
                    noteMsg = "No eligible receiver available: " + round.skipped.get(0).reason + ".";
                }

                round.note = noteMsg;
                result.rounds.add(round);
                break;
            }

            round.selectedReceiverID = receiver.getReceiverID();
            round.selectedReceiverName = receiver.getName();
            round.winnerReceiverID = receiver.getReceiverID();
            round.winnerReceiverName = receiver.getName();

            FeasibilityAssessment assessment = feasibilityService.assessVolunteerFeasibility(donation, receiver);
            if (assessment.status != FeasibilityStatus.FEASIBLE || assessment.volunteerID.isEmpty()) {
                round.note = assessment.reason.isEmpty() ?
                        ("No feasible volunteer available for " + receiver.getName() + ".") : assessment.reason;
                result.rounds.add(round);
                break;
            }

            Volunteer volunteer = state.volunteerStore.find(assessment.volunteerID);
            if (volunteer == null) {
                round.note = "Volunteer record not found.";
                result.rounds.add(round);
                break;
            }

            double allocationQty = Math.min(donation.getRemainingQty(), receiver.getRemainingNeedQty());
            if (allocationQty < NetworkState.MIN_FOOD_QTY) {
                round.note = "Allocation quantity is below minimum food quantity.";
                result.rounds.add(round);
                break;
            }

            double pickupDistance = state.locationGraph.shortestDistance(volunteer.getCurrentLocation(), donor.getLocationId());
            double deliveryDistance = state.locationGraph.shortestDistance(donor.getLocationId(), receiver.getLocationId());
            if (pickupDistance < 0 || deliveryDistance < 0) {
                round.note = "Route not available.";
                result.rounds.add(round);
                break;
            }

            int pickupTravelTime = FeasibilityService.calculateTravelTime(pickupDistance);
            int currentTime = state.simulationClock.getNow();
            int completionTime = currentTime + assessment.totalTravelMinutes;

            if (currentTime + pickupTravelTime > donation.getExpiryTime()) {
                round.note = "Food will expire before the volunteer reaches the donor for pickup.";
                result.rounds.add(round);
                break;
            }

            if (completionTime > donation.getExpiryTime()) {
                round.note = "Food will expire before reaching the receiver. The delivery cannot be completed within the food's expiry time.";
                result.rounds.add(round);
                break;
            }

            Delivery delivery = new Delivery();
            delivery.setDeliveryID(state.idGenerator.generateID("T"));
            delivery.setDonationID(donationID);
            delivery.setReceiverID(receiver.getReceiverID());
            delivery.setVolunteerID(assessment.volunteerID);
            delivery.setQty(allocationQty);
            delivery.setStatus(DeliveryStatus.ASSIGNED);
            delivery.setPickupTime(currentTime + pickupTravelTime);
            delivery.setCompletionTime(completionTime);

            if (!state.deliveryStore.insert(delivery.getDeliveryID(), delivery)) {
                round.note = "Could not insert delivery into store.";
                result.rounds.add(round);
                break;
            }

            state.eventHeap.push(delivery.getPickupTime(), delivery.getDeliveryID(), EventMinHeap.EventType.PICKUP_EVENT);
            state.eventHeap.push(delivery.getCompletionTime(), delivery.getDeliveryID(), EventMinHeap.EventType.DELIVERY_EVENT);

            donation.deductQuantity(allocationQty);
            receiver.fulfillNeed(allocationQty);

            if (donation.getRemainingQty() <= 0.000001) {
                donation.setRemainingQty(0.0);
                donation.setStatus(DonationStatus.FULLY_ALLOCATED);
            } else {
                donation.setStatus(DonationStatus.PARTIALLY_ALLOCATED);
            }

            volunteer.setFreeAt(completionTime);

            state.logEvent("Delivery " + delivery.getDeliveryID() +
                    " created for donation " + donationID +
                    ". Quantity: " + NetworkState.formatKg(allocationQty) + " kg.");

            CreatedDeliveryTrace dTrace = new CreatedDeliveryTrace();
            dTrace.created = true;
            dTrace.deliveryID = delivery.getDeliveryID();
            dTrace.donationID = delivery.getDonationID();
            dTrace.receiverID = delivery.getReceiverID();
            dTrace.receiverName = receiver.getName();
            dTrace.volunteerID = delivery.getVolunteerID();
            dTrace.qty = delivery.getQty();
            dTrace.pickupTime = delivery.getPickupTime();
            dTrace.pickupTimeFormatted = Clock.formatTime(delivery.getPickupTime());
            dTrace.completionTime = delivery.getCompletionTime();
            dTrace.completionTimeFormatted = Clock.formatTime(delivery.getCompletionTime());

            round.delivery = dTrace;
            result.deliveriesCreated.add(dTrace);
            result.rounds.add(round);
        }

        if (donation.getRemainingQty() >= NetworkState.MIN_FOOD_QTY &&
                donation.getStatus() != DonationStatus.EXPIRED &&
                donation.getStatus() != DonationStatus.FULLY_ALLOCATED) {

            if (result.deliveriesCreated.isEmpty() && donation.getStatus() == DonationStatus.AVAILABLE) {
                donation.setStatus(DonationStatus.WAITING);
            }
            if (!donation.isInWaitingQueue()) {
                state.waitingQueue.enqueue(donationID);
                donation.setInWaitingQueue(true);
                state.logEvent("Donation " + donationID + " added to waiting queue (" +
                        NetworkState.formatKg(donation.getRemainingQty()) + " kg remaining).");
            }
        }

        result.leftoverQty = donation.getRemainingQty();
        result.status = donation.getStatus().toDisplayString();

        if (result.deliveriesCreated.isEmpty()) {
            if (!result.rounds.isEmpty() && !result.rounds.get(0).note.isEmpty()) {
                result.message = result.rounds.get(0).note;
            } else {
                result.message = "No deliveries could be created for donation " + donationID + ".";
            }
        } else {
            result.message = "Created " + result.deliveriesCreated.size() +
                    " delivery(s) for donation " + donationID + ".";
        }

        return result;
    }

    public synchronized AllocationResult allocateMostUrgentDonation() {
        DonationExpiryMinHeap heapCopy = state.donationExpiryHeap.makeCopy();

        while (!heapCopy.empty()) {
            DonationExpiryMinHeap.DonationHeapNode node = heapCopy.pop();
            if (node == null) {
                break;
            }

            FoodDonation d = state.donationStore.find(node.donationID);
            if (d == null) {
                continue;
            }
            if (d.getStatus() == DonationStatus.EXPIRED ||
                    d.getStatus() == DonationStatus.FULLY_ALLOCATED) {
                continue;
            }
            if (state.simulationClock.getNow() >= d.getExpiryTime()) {
                continue;
            }
            if (d.getRemainingQty() < NetworkState.MIN_FOOD_QTY) {
                continue;
            }

            return allocateDonationById(d.getDonationID());
        }

        AllocationResult emptyResult = new AllocationResult();
        emptyResult.eligible = false;
        emptyResult.message = "No eligible donations available for allocation.";
        return emptyResult;
    }

    // Overloaded allocate() method to demonstrate compile-time polymorphism
    public synchronized AllocationResult allocate() {
        return allocateMostUrgentDonation();
    }

    public synchronized AllocationResult allocate(String donationID) {
        if (donationID == null || donationID.trim().isEmpty()) {
            return allocateMostUrgentDonation();
        }
        return allocateDonationById(donationID.trim());
    }

    public synchronized WaitingPassResult runWaitingQueuePass(String triggerReason) {
        WaitingPassResult pass = new WaitingPassResult();
        int initialCount = state.waitingQueue.size();
        if (initialCount == 0) {
            return pass;
        }

        state.logEvent("Auto-match pass started (" + triggerReason + "), checking " +
                initialCount + " waiting donation(s).");

        for (int i = 0; i < initialCount; ++i) {
            String donationID = state.waitingQueue.dequeue();
            if (donationID == null) {
                break;
            }
            pass.checkedCount++;

            FoodDonation donation = state.donationStore.find(donationID);
            if (donation != null) {
                donation.setInWaitingQueue(false);
            }
            state.logEvent("Donation " + donationID + " dequeued from waiting queue for matching.");

            if (donation == null ||
                    donation.getStatus() == DonationStatus.EXPIRED ||
                    donation.getStatus() == DonationStatus.FULLY_ALLOCATED ||
                    donation.getExpiryTime() <= state.simulationClock.getNow() ||
                    donation.getRemainingQty() < NetworkState.MIN_FOOD_QTY) {
                pass.droppedCount++;
                continue;
            }

            AllocationResult alloc = allocateDonationById(donationID);
            pass.deliveriesCreated.addAll(alloc.deliveriesCreated);
        }

        return pass;
    }
}
