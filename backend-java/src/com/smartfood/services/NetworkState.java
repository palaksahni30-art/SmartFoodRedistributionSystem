package com.smartfood.services;

import com.smartfood.datastructures.*;
import com.smartfood.models.*;
import com.smartfood.utils.Clock;
import com.smartfood.utils.IDGenerator;

import java.util.*;

public class NetworkState {

    public static final double MIN_FOOD_QTY = 2.0;
    public static final double VOLUNTEER_SPEED = 20.0; // km/h

    public final RecordStore<Donor> donorStore = new RecordStore<>();
    public final RecordStore<Receiver> receiverStore = new RecordStore<>();
    public final RecordStore<Volunteer> volunteerStore = new RecordStore<>();
    public final RecordStore<FoodDonation> donationStore = new RecordStore<>();
    public final RecordStore<Delivery> deliveryStore = new RecordStore<>();

    public final DonationExpiryMinHeap donationExpiryHeap = new DonationExpiryMinHeap();
    public final EventMinHeap eventHeap = new EventMinHeap();
    public final FIFOQueue<String> waitingQueue = new FIFOQueue<>();

    public final LocationGraph locationGraph = new LocationGraph();
    public final Clock simulationClock = new Clock();
    public final IDGenerator idGenerator = new IDGenerator();

    public double totalKgDelivered = 0.0;
    public double totalKgWasted = 0.0;
    public boolean autoMatchEnabled = false;

    public final List<String> eventLog = new ArrayList<>();

    public static final Set<String> VALID_LOCATIONS = new HashSet<>(Arrays.asList(
            "L001", "L002", "L003", "L004", "L005",
            "L006", "L007", "L008", "L009", "L010"
    ));

    public synchronized void logEvent(String message) {
        String entry = simulationClock.getFormattedTime() + " | " + message;
        eventLog.add(entry);
    }

    public static String formatKg(double kg) {
        return String.format(Locale.US, "%.1f", kg);
    }

    public static String trim(String s) {
        return s != null ? s.trim() : "";
    }

    public static String normalizeFoodType(String food) {
        return food != null ? food.trim().toLowerCase(Locale.US) : "";
    }

    public static boolean isValidPhone(String phone) {
        if (phone == null || phone.length() != 10) {
            return false;
        }
        for (int i = 0; i < phone.length(); i++) {
            char c = phone.charAt(i);
            if (c < '0' || c > '9') {
                return false;
            }
        }
        return true;
    }

    public static boolean validLocation(String location) {
        return location != null && VALID_LOCATIONS.contains(location.trim());
    }

    public synchronized void seedGraph() {
        locationGraph.clear();
        locationGraph.addEdge("L001", "L002", 5);
        locationGraph.addEdge("L001", "L003", 10);
        locationGraph.addEdge("L002", "L003", 2);
        locationGraph.addEdge("L002", "L004", 7);
        locationGraph.addEdge("L003", "L005", 4);
        locationGraph.addEdge("L004", "L005", 3);
        locationGraph.addEdge("L004", "L006", 8);
        locationGraph.addEdge("L005", "L007", 6);
        locationGraph.addEdge("L006", "L008", 5);
        locationGraph.addEdge("L007", "L008", 2);
        locationGraph.addEdge("L008", "L009", 4);
        locationGraph.addEdge("L009", "L010", 3);
    }

    public synchronized void seedDemoData() {
        donorStore.clear();
        receiverStore.clear();
        volunteerStore.clear();
        donationStore.clear();
        deliveryStore.clear();

        eventLog.clear();
        eventHeap.clear();
        donationExpiryHeap.clear();
        waitingQueue.clear();
        autoMatchEnabled = false;

        totalKgDelivered = 0.0;
        totalKgWasted = 0.0;
        idGenerator.reset();
        simulationClock.reset();

        // Recreate clock starting at Day 1, 14:00 (now = 0)
        // Advance clock back to 0 by creating a fresh Clock if needed or tracking now
        // The Clock class initialized now to 0
        seedGraph();

        // 1. Add demo donors
        Donor d1 = new Donor(idGenerator.generateID("D"), "Demo Donor 1", "9876543210", "L001");
        Donor d2 = new Donor(idGenerator.generateID("D"), "Demo Donor 2", "9876543211", "L003");
        donorStore.insert(d1.getDonorID(), d1);
        donorStore.insert(d2.getDonorID(), d2);

        // 2. Add demo receivers
        Receiver r1 = new NGO(idGenerator.generateID("R"), "Helping Hands", "9876543212", "L002",
                normalizeFoodType("Rice"), 4.0, NeedPriority.HIGH);
        Receiver r2 = new NGO(idGenerator.generateID("R"), "Food Care", "9876543213", "L003",
                normalizeFoodType("Rice"), 3.0, NeedPriority.NORMAL);
        receiverStore.insert(r1.getReceiverID(), r1);
        receiverStore.insert(r2.getReceiverID(), r2);

        // 3. Add demo volunteers
        Volunteer v1 = new Volunteer(idGenerator.generateID("V"), "Demo Volunteer 1", "9876543214", "L001", 90);
        Volunteer v2 = new Volunteer(idGenerator.generateID("V"), "Demo Volunteer 2", "9876543215", "L004", 0);
        volunteerStore.insert(v1.getVolunteerID(), v1);
        volunteerStore.insert(v2.getVolunteerID(), v2);

        // 4. Add demo donation
        FoodDonation f1 = new FoodDonation(
                idGenerator.generateID("F"),
                d1.getDonorID(),
                normalizeFoodType("Rice"),
                10.0,
                simulationClock.getNow() + 300,
                false
        );
        donationStore.insert(f1.getDonationID(), f1);
        donationExpiryHeap.push(f1.getExpiryTime(), f1.getDonationID());
    }
}
