import java.util.*;

/**
 * ============================================================================
 *           SMART FOOD REDISTRIBUTION NETWORK — JAVA LAB PRESENTATION
 * ============================================================================
 *
 * Subject: Object-Oriented Programming (Java) Lab Project
 * Architecture: Consolidated Presentation Version (All-in-One Source File)
 *
 * This file contains the complete, working object-oriented implementation of the
 * Smart Food Redistribution Network. All domain models, interfaces, custom data
 * structures, greedy allocation algorithms, discrete-event simulation, and services
 * are consolidated into this single file for presentation and lab viva evaluation.
 *
 * TABLE OF CONTENTS:
 *  1. ENUMS (DonationStatus, DeliveryStatus, NeedPriority, FeasibilityStatus)
 *  2. INTERFACES (Matchable, Trackable, Notifiable)
 *  3. ABSTRACT BASE CLASS (User)
 *  4. USER INHERITANCE HIERARCHY (Donor, Volunteer, Receiver, NGO, CommunityKitchen, StreetSpot)
 *  5. DOMAIN MODELS & TRACE STRUCTS (FoodDonation, Delivery, Location, Traces)
 *  6. CUSTOM EXCEPTIONS (Validation, RecordNotFound, Allocation, etc.)
 *  7. CUSTOM HASH TABLE (RecordStore<T> with separate-chaining and rehashing)
 *  8. CUSTOM BINARY MIN-HEAPS (DonationExpiryMinHeap & EventMinHeap)
 *  9. CUSTOM FIFO QUEUE (FIFOQueue<T> singly linked list)
 * 10. GRAPH & DIJKSTRA ALGORITHM (LocationGraph with shortest path reconstruction)
 * 11. CENTRAL NETWORK STATE (NetworkState)
 * 12. VOLUNTEER FEASIBILITY SERVICE (FeasibilityService with 3-leg assessment)
 * 13. GREEDY MULTI-CRITERIA ALLOCATION SERVICE (AllocationService)
 * 14. DISCRETE-EVENT SIMULATION SERVICE (SimulationService with clock progression)
 * 15. NOTIFICATION SERVICE (NotificationService implementing Notifiable)
 * 16. SUPPORTING UTILITIES (Clock, IDGenerator)
 * 17. MAIN PRESENTATION DEMONSTRATION (Live interactive execution)
 * ============================================================================
 */
public class SmartFoodRedistribution {

    // ========================================================================
    // 1. ENUMS
    // ========================================================================

    /**
     * Represents the lifecycle status of a food donation.
     */
    public enum DonationStatus {
        AVAILABLE,
        WAITING,
        PARTIALLY_ALLOCATED,
        FULLY_ALLOCATED,
        EXPIRED;

        public String toDisplayString() {
            switch (this) {
                case AVAILABLE: return "AVAILABLE";
                case WAITING: return "WAITING";
                case PARTIALLY_ALLOCATED: return "PARTIALLY ALLOCATED";
                case FULLY_ALLOCATED: return "FULLY ALLOCATED";
                case EXPIRED: return "EXPIRED";
                default: return "UNKNOWN";
            }
        }
    }

    /**
     * Represents the real-time progression of a volunteer delivery.
     */
    public enum DeliveryStatus {
        ASSIGNED,
        PICKED_UP,
        DELIVERED;

        public String toDisplayString() {
            switch (this) {
                case ASSIGNED: return "ASSIGNED";
                case PICKED_UP: return "PICKED UP";
                case DELIVERED: return "DELIVERED";
                default: return "UNKNOWN";
            }
        }
    }

    /**
     * Priority level of receiving organizations.
     * Normalized in greedy scoring: Normal (1) = 0.0, High (2) = 0.5, Emergency (3) = 1.0.
     */
    public enum NeedPriority {
        NORMAL(1, "Normal"),
        HIGH(2, "High"),
        EMERGENCY(3, "Emergency");

        private final int value;
        private final String text;

        NeedPriority(int value, String text) {
            this.value = value;
            this.text = text;
        }

        public int getValue() {
            return value;
        }

        public String getText() {
            return text;
        }

        public static NeedPriority fromInt(int val) {
            for (NeedPriority p : values()) {
                if (p.value == val) return p;
            }
            return NORMAL;
        }
    }

    /**
     * Status outcomes for volunteer journey feasibility.
     */
    public enum FeasibilityStatus {
        FEASIBLE,
        EXPIRES_BEFORE_PICKUP,
        EXPIRES_DURING_DELIVERY,
        NO_AVAILABLE_VOLUNTEER,
        NO_ROUTE
    }


    // ========================================================================
    // 2. INTERFACES
    // ========================================================================

    /**
     * [OOP INTERFACE] Matchable
     * Defines food matching and compatibility checks.
     */
    public interface Matchable {
        boolean canAccept(String foodType, double quantity, boolean readyToEat);
        double getRemainingNeed();
        String getTargetFoodType();
    }

    /**
     * [OOP INTERFACE] Trackable
     * Defines lifecycle tracking behavior across time and location.
     */
    public interface Trackable {
        String getTrackingID();
        String getStatusString();
        String getCurrentLocationId();
    }

    /**
     * [OOP INTERFACE] Notifiable
     * Defines event notification handlers for status updates and simulation alerts.
     */
    public interface Notifiable {
        void onEvent(String message);
        void onDeliveryStatusChanged(String deliveryID, String oldStatus, String newStatus);
        void onDonationExpired(String donationID, double wastedKg);
    }


    // ========================================================================
    // 3. ABSTRACT BASE CLASS: User
    // ========================================================================

    /**
     * [OOP ABSTRACTION & ENCAPSULATION]
     * Abstract base class representing any participant in the redistribution network.
     * Encapsulates common identification and contact details with private fields.
     */
    public static abstract class User {
        private String id;
        private String name;
        private String phone;
        private String locationId;

        public User() {}

        public User(String id, String name, String phone, String locationId) {
            setId(id);
            setName(name);
            setPhone(phone);
            setLocationId(locationId);
        }

        // [RUNTIME POLYMORPHISM] Must be implemented by all subclasses
        public abstract String getUserType();

        public String getId() { return id; }
        public void setId(String id) {
            if (id == null || id.trim().isEmpty()) {
                throw new IllegalArgumentException("User ID cannot be empty.");
            }
            this.id = id.trim();
        }

        public String getName() { return name; }
        public void setName(String name) {
            if (name == null || name.trim().isEmpty()) {
                throw new IllegalArgumentException("User name cannot be empty.");
            }
            this.name = name.trim();
        }

        public String getPhone() { return phone; }
        public void setPhone(String phone) {
            if (phone == null || phone.trim().isEmpty()) {
                throw new IllegalArgumentException("Phone number cannot be empty.");
            }
            this.phone = phone.trim();
        }

        public String getLocationId() { return locationId; }
        public void setLocationId(String locationId) {
            if (locationId == null || locationId.trim().isEmpty()) {
                throw new IllegalArgumentException("Location cannot be empty.");
            }
            this.locationId = locationId.trim();
        }

        @Override
        public String toString() {
            return String.format("%s[id=%s, name=%s, location=%s]", getUserType(), id, name, locationId);
        }
    }


    // ========================================================================
    // 4. USER INHERITANCE HIERARCHY
    // ========================================================================

    /**
     * [INHERITANCE] Donor extends User.
     * Represents individuals, restaurants, or supermarkets donating surplus food.
     */
    public static class Donor extends User {
        public Donor() { super(); }
        public Donor(String donorID, String name, String phone, String locationId) {
            super(donorID, name, phone, locationId);
        }

        public String getDonorID() { return getId(); }
        public void setDonorID(String donorID) { setId(donorID); }

        @Override
        public String getUserType() { return "Donor"; }
    }

    /**
     * [INHERITANCE & INTERFACE] Volunteer extends User implements Trackable.
     * Represents transport volunteers who collect and deliver food.
     */
    public static class Volunteer extends User implements Trackable {
        private int freeAt; // Simulation minute when volunteer finishes current task

        public Volunteer() {
            super();
            this.freeAt = 0;
        }

        public Volunteer(String volunteerID, String name, String phone, String currentLocation) {
            this(volunteerID, name, phone, currentLocation, 0);
        }

        public Volunteer(String volunteerID, String name, String phone, String currentLocation, int freeAt) {
            super(volunteerID, name, phone, currentLocation);
            this.freeAt = Math.max(0, freeAt);
        }

        public String getVolunteerID() { return getId(); }
        public void setVolunteerID(String volunteerID) { setId(volunteerID); }

        public String getCurrentLocation() { return getLocationId(); }
        public void setCurrentLocation(String currentLocation) { setLocationId(currentLocation); }

        public int getFreeAt() { return freeAt; }
        public void setFreeAt(int freeAt) { this.freeAt = Math.max(0, freeAt); }

        public boolean isAvailable(int currentTime) {
            return freeAt <= currentTime;
        }

        @Override
        public String getUserType() { return "Volunteer"; }

        @Override
        public String getTrackingID() { return getId(); }

        @Override
        public String getStatusString() {
            return freeAt == 0 ? "AVAILABLE" : ("BUSY_UNTIL_" + freeAt);
        }

        @Override
        public String getCurrentLocationId() { return getLocationId(); }
    }

    /**
     * [INHERITANCE, ABSTRACTION & INTERFACE] Receiver extends User implements Matchable.
     * Abstract base class for all organizations receiving surplus food.
     */
    public static abstract class Receiver extends User implements Matchable {
        private String foodType;
        private double requiredQty;
        private double remainingNeedQty;
        private NeedPriority needPriority;

        public Receiver() {
            super();
            this.needPriority = NeedPriority.NORMAL;
        }

        public Receiver(String id, String name, String phone, String locationId,
                        String foodType, double requiredQty, NeedPriority priority) {
            super(id, name, phone, locationId);
            setFoodType(foodType);
            setRequiredQty(requiredQty);
            this.remainingNeedQty = requiredQty;
            setNeedPriority(priority);
        }

        public abstract String getReceiverType();

        @Override
        public abstract boolean canAccept(String food, double quantity, boolean readyToEat);

        public String getReceiverID() { return getId(); }
        public void setReceiverID(String receiverID) { setId(receiverID); }

        public String getFoodType() { return foodType; }
        public void setFoodType(String foodType) {
            if (foodType == null || foodType.trim().isEmpty()) {
                throw new IllegalArgumentException("Food type cannot be empty.");
            }
            this.foodType = foodType.trim().toLowerCase(Locale.US);
        }

        public double getRequiredQty() { return requiredQty; }
        public void setRequiredQty(double requiredQty) {
            if (requiredQty <= 0) {
                throw new IllegalArgumentException("Required quantity must be positive.");
            }
            this.requiredQty = requiredQty;
        }

        public double getRemainingNeedQty() { return remainingNeedQty; }
        public void setRemainingNeedQty(double remainingNeedQty) {
            this.remainingNeedQty = Math.max(0.0, remainingNeedQty);
        }

        public void fulfillNeed(double qty) {
            this.remainingNeedQty = Math.max(0.0, this.remainingNeedQty - qty);
        }

        public NeedPriority getNeedPriority() { return needPriority; }
        public void setNeedPriority(NeedPriority needPriority) {
            this.needPriority = needPriority != null ? needPriority : NeedPriority.NORMAL;
        }

        @Override
        public String getUserType() { return "Receiver"; }

        @Override
        public double getRemainingNeed() { return remainingNeedQty; }

        @Override
        public String getTargetFoodType() { return foodType; }
    }

    /**
     * [POLYMORPHISM] NGO Subclass of Receiver.
     * Can cook raw groceries or distribute prepared meals.
     */
    public static class NGO extends Receiver {
        public NGO() { super(); }
        public NGO(String id, String name, String phone, String locationId,
                   String foodType, double requiredQty, NeedPriority priority) {
            super(id, name, phone, locationId, foodType, requiredQty, priority);
        }

        @Override
        public String getReceiverType() { return "NGO"; }

        @Override
        public boolean canAccept(String food, double quantity, boolean readyToEat) {
            if (food == null) return false;
            return food.trim().equalsIgnoreCase(getFoodType()) &&
                   quantity > 0 &&
                   getRemainingNeedQty() > 0;
        }
    }

    /**
     * [POLYMORPHISM] CommunityKitchen Subclass of Receiver.
     */
    public static class CommunityKitchen extends Receiver {
        public CommunityKitchen() { super(); }
        public CommunityKitchen(String id, String name, String phone, String locationId,
                                String foodType, double requiredQty, NeedPriority priority) {
            super(id, name, phone, locationId, foodType, requiredQty, priority);
        }

        @Override
        public String getReceiverType() { return "Community Kitchen"; }

        @Override
        public boolean canAccept(String food, double quantity, boolean readyToEat) {
            if (food == null) return false;
            return food.trim().equalsIgnoreCase(getFoodType()) &&
                   quantity > 0 &&
                   getRemainingNeedQty() > 0;
        }
    }

    /**
     * [POLYMORPHISM] StreetSpot Subclass of Receiver.
     * Has no cooking facility, therefore strictly requires readyToEat == true.
     */
    public static class StreetSpot extends Receiver {
        public StreetSpot() { super(); }
        public StreetSpot(String id, String name, String phone, String locationId,
                          String foodType, double requiredQty, NeedPriority priority) {
            super(id, name, phone, locationId, foodType, requiredQty, priority);
        }

        @Override
        public String getReceiverType() { return "Street Spot"; }

        @Override
        public boolean canAccept(String food, double quantity, boolean readyToEat) {
            if (food == null) return false;
            return food.trim().equalsIgnoreCase(getFoodType()) &&
                   quantity > 0 &&
                   getRemainingNeedQty() > 0 &&
                   readyToEat; // Cooking restriction rule
        }
    }


    // ========================================================================
    // 5. DOMAIN MODELS & TRACE STRUCTS
    // ========================================================================

    /**
     * Represents a registered surplus food donation batch.
     */
    public static class FoodDonation implements Trackable {
        private String donationID;
        private String donorID;
        private String foodType;
        private double totalQty;
        private double remainingQty;
        private int expiryTime; // Simulation minutes from start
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

        public String getDonationID() { return donationID; }
        public void setDonationID(String donationID) { this.donationID = donationID.trim(); }

        public String getDonorID() { return donorID; }
        public void setDonorID(String donorID) { this.donorID = donorID.trim(); }

        public String getFoodType() { return foodType; }
        public void setFoodType(String foodType) { this.foodType = foodType.trim().toLowerCase(Locale.US); }

        public double getTotalQty() { return totalQty; }
        public void setTotalQty(double totalQty) { this.totalQty = totalQty; }

        public double getRemainingQty() { return remainingQty; }
        public void setRemainingQty(double remainingQty) { this.remainingQty = Math.max(0.0, remainingQty); }
        public void deductQuantity(double qty) { this.remainingQty = Math.max(0.0, this.remainingQty - qty); }

        public int getExpiryTime() { return expiryTime; }
        public void setExpiryTime(int expiryTime) { this.expiryTime = expiryTime; }

        public boolean isReadyToEat() { return readyToEat; }
        public void setReadyToEat(boolean readyToEat) { this.readyToEat = readyToEat; }

        public DonationStatus getStatus() { return status; }
        public void setStatus(DonationStatus status) { this.status = status; }

        public boolean isInWaitingQueue() { return inWaitingQueue; }
        public void setInWaitingQueue(boolean inWaitingQueue) { this.inWaitingQueue = inWaitingQueue; }

        @Override public String getTrackingID() { return donationID; }
        @Override public String getStatusString() { return status.toDisplayString(); }
        @Override public String getCurrentLocationId() { return ""; }
    }

    /**
     * [COMPOSITION] Delivery entity composed of donation, receiver, and volunteer details.
     */
    public static class Delivery implements Trackable {
        private String deliveryID;
        private String donationID;
        private String receiverID;
        private String volunteerID;
        private double qty;
        private DeliveryStatus status;
        private int pickupTime;
        private int completionTime;

        public Delivery() { this.status = DeliveryStatus.ASSIGNED; }

        public Delivery(String deliveryID, String donationID, String receiverID,
                        String volunteerID, double qty, int pickupTime, int completionTime) {
            this.deliveryID = deliveryID;
            this.donationID = donationID;
            this.receiverID = receiverID;
            this.volunteerID = volunteerID;
            this.qty = qty;
            this.status = DeliveryStatus.ASSIGNED;
            this.pickupTime = pickupTime;
            this.completionTime = completionTime;
        }

        public String getDeliveryID() { return deliveryID; }
        public void setDeliveryID(String deliveryID) { this.deliveryID = deliveryID; }

        public String getDonationID() { return donationID; }
        public void setDonationID(String donationID) { this.donationID = donationID; }

        public String getReceiverID() { return receiverID; }
        public void setReceiverID(String receiverID) { this.receiverID = receiverID; }

        public String getVolunteerID() { return volunteerID; }
        public void setVolunteerID(String volunteerID) { this.volunteerID = volunteerID; }

        public double getQty() { return qty; }
        public void setQty(double qty) { this.qty = qty; }

        public DeliveryStatus getStatus() { return status; }
        public void setStatus(DeliveryStatus status) { this.status = status; }

        public int getPickupTime() { return pickupTime; }
        public void setPickupTime(int pickupTime) { this.pickupTime = pickupTime; }

        public int getCompletionTime() { return completionTime; }
        public void setCompletionTime(int completionTime) { this.completionTime = completionTime; }

        @Override public String getTrackingID() { return deliveryID; }
        @Override public String getStatusString() { return status.toDisplayString(); }
        @Override public String getCurrentLocationId() { return ""; }
    }

    public static class Location {
        public String locationId;
        public String name;
        public Location(String locationId, String name) {
            this.locationId = locationId;
            this.name = name;
        }
    }

    public static class FeasibilityAssessment {
        public FeasibilityStatus status = FeasibilityStatus.NO_AVAILABLE_VOLUNTEER;
        public String volunteerID = "";
        public int totalTravelMinutes = 0;
        public int pickupMinutes = 0;
        public int deliveryMinutes = 0;
        public String reason = "";
    }

    public static class ScoreBreakdown {
        public double priorityScore;
        public double quantityFit;
        public double closenessScore;
        public double finalScore;

        public ScoreBreakdown(double p, double q, double c, double f) {
            this.priorityScore = p;
            this.quantityFit = q;
            this.closenessScore = c;
            this.finalScore = f;
        }
    }

    public static class ReceiverCandidateTrace {
        public String receiverID;
        public String receiverName;
        public String receiverType;
        public String locationId;
        public double distanceKm;
        public String volunteerID;
        public int travelMinutes;
        public ScoreBreakdown score;

        public ReceiverCandidateTrace(String id, String n, String t, String loc, double d, String v, int tm, ScoreBreakdown s) {
            this.receiverID = id;
            this.receiverName = n;
            this.receiverType = t;
            this.locationId = loc;
            this.distanceKm = d;
            this.volunteerID = v;
            this.travelMinutes = tm;
            this.score = s;
        }
    }

    public static class SkippedReceiverTrace {
        public String receiverID;
        public String receiverName;
        public String receiverType;
        public String reason;

        public SkippedReceiverTrace(String id, String n, String t, String r) {
            this.receiverID = id;
            this.receiverName = n;
            this.receiverType = t;
            this.reason = r;
        }
    }

    public static class CreatedDeliveryTrace {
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
    }

    public static class AllocationRoundTrace {
        public int roundNumber = 0;
        public double remainingDonationQty = 0.0;
        public List<ReceiverCandidateTrace> candidates = new ArrayList<>();
        public List<SkippedReceiverTrace> skipped = new ArrayList<>();
        public String selectedReceiverID = "";
        public String selectedReceiverName = "";
        public double selectedScore = 0.0;
        public CreatedDeliveryTrace delivery = new CreatedDeliveryTrace();
        public String note = "";
    }

    public static class AllocationResult {
        public boolean eligible = false;
        public String message = "";
        public String donationID = "";
        public String donorID = "";
        public String foodType = "";
        public double initialQty = 0.0;
        public double leftoverQty = 0.0;
        public String status = "";
        public List<CreatedDeliveryTrace> deliveriesCreated = new ArrayList<>();
        public List<AllocationRoundTrace> rounds = new ArrayList<>();
    }

    public static class WaitingPassResult {
        public int checkedCount = 0;
        public int droppedCount = 0;
        public List<CreatedDeliveryTrace> deliveriesCreated = new ArrayList<>();
    }


    // ========================================================================
    // 6. CUSTOM EXCEPTIONS
    // ========================================================================

    public static class ValidationException extends Exception {
        public ValidationException(String message) { super(message); }
    }

    public static class RecordNotFoundException extends Exception {
        public RecordNotFoundException(String message) { super(message); }
    }

    public static class AllocationException extends Exception {
        public AllocationException(String message) { super(message); }
    }

    public static class InvalidLocationException extends ValidationException {
        public InvalidLocationException(String message) { super(message); }
    }

    public static class InvalidDonationException extends ValidationException {
        public InvalidDonationException(String message) { super(message); }
    }


    // ========================================================================
    // 7. CUSTOM HASH TABLE: RecordStore<T>
    // ========================================================================

    /**
     * [CUSTOM DATA STRUCTURE: HASH TABLE]
     * Handcrafted Separate-Chaining Hash Table using generic bucket arrays and singly linked nodes.
     * Features:
     *  - Polynomial rolling hash function (h * 31 + char).
     *  - Dynamic rehashing at load factor > 0.75 by relinking existing nodes.
     *  - O(1) average lookup, insert, update, remove.
     *  - Bucket inspection for viva demonstration.
     */
    public static class RecordStore<T> {
        public static class Node<T> {
            public String key;
            public T value;
            public Node<T> next;

            public Node(String key, T value, Node<T> next) {
                this.key = key;
                this.value = value;
                this.next = next;
            }
        }

        public static class BucketEntry {
            public int index;
            public int chainLength;
            public List<String> keys;

            public BucketEntry(int index, int chainLength, List<String> keys) {
                this.index = index;
                this.chainLength = chainLength;
                this.keys = keys;
            }
        }

        public static class BucketInfo {
            public int size;
            public int bucketCount;
            public double loadFactor;
            public List<BucketEntry> buckets;

            public BucketInfo(int size, int bucketCount, double loadFactor, List<BucketEntry> buckets) {
                this.size = size;
                this.bucketCount = bucketCount;
                this.loadFactor = loadFactor;
                this.buckets = buckets;
            }
        }

        @SuppressWarnings("unchecked")
        private Node<T>[] buckets;
        private final int initialBucketCount;
        private int count;
        private final double maxLoadFactor;

        @SuppressWarnings("unchecked")
        public RecordStore(int initialBuckets, double maxLoad) {
            this.initialBucketCount = Math.max(1, initialBuckets);
            this.maxLoadFactor = maxLoad > 0 ? maxLoad : 0.75;
            this.buckets = (Node<T>[]) new Node[this.initialBucketCount];
            this.count = 0;
        }

        public RecordStore() {
            this(16, 0.75);
        }

        private int hashKey(String key, int mod) {
            long h = 0;
            for (int i = 0; i < key.length(); i++) {
                h = h * 31L + (int) key.charAt(i);
            }
            int hash = (int) (h % mod);
            if (hash < 0) hash += mod;
            return hash;
        }

        @SuppressWarnings("unchecked")
        private void rehash(int newBucketCount) {
            Node<T>[] newBuckets = (Node<T>[]) new Node[newBucketCount];
            for (int i = 0; i < buckets.length; i++) {
                Node<T> curr = buckets[i];
                while (curr != null) {
                    Node<T> nextNode = curr.next;
                    int newIdx = hashKey(curr.key, newBucketCount);
                    curr.next = newBuckets[newIdx];
                    newBuckets[newIdx] = curr;
                    curr = nextNode;
                }
            }
            this.buckets = newBuckets;
        }

        public synchronized boolean insert(String id, T record) {
            if (id == null) return false;
            int idx = hashKey(id, buckets.length);
            Node<T> curr = buckets[idx];
            while (curr != null) {
                if (curr.key.equals(id)) return false;
                curr = curr.next;
            }

            if (((double) (count + 1)) / buckets.length > maxLoadFactor) {
                rehash(buckets.length * 2);
                idx = hashKey(id, buckets.length);
            }

            buckets[idx] = new Node<>(id, record, buckets[idx]);
            count++;
            return true;
        }

        public synchronized T find(String id) {
            if (id == null) return null;
            int idx = hashKey(id, buckets.length);
            Node<T> curr = buckets[idx];
            while (curr != null) {
                if (curr.key.equals(id)) return curr.value;
                curr = curr.next;
            }
            return null;
        }

        public synchronized boolean update(String id, T record) {
            if (id == null) return false;
            int idx = hashKey(id, buckets.length);
            Node<T> curr = buckets[idx];
            while (curr != null) {
                if (curr.key.equals(id)) {
                    curr.value = record;
                    return true;
                }
                curr = curr.next;
            }
            return false;
        }

        public synchronized boolean remove(String id) {
            if (id == null) return false;
            int idx = hashKey(id, buckets.length);
            Node<T> curr = buckets[idx];
            Node<T> prev = null;
            while (curr != null) {
                if (curr.key.equals(id)) {
                    if (prev == null) buckets[idx] = curr.next;
                    else prev.next = curr.next;
                    count--;
                    return true;
                }
                prev = curr;
                curr = curr.next;
            }
            return false;
        }

        public synchronized boolean contains(String id) { return find(id) != null; }
        public synchronized int size() { return count; }

        @SuppressWarnings("unchecked")
        public synchronized void clear() {
            buckets = (Node<T>[]) new Node[initialBucketCount];
            count = 0;
        }

        private static class KeyValueEntry<V> implements Comparable<KeyValueEntry<V>> {
            final String key;
            final V value;
            KeyValueEntry(String key, V value) {
                this.key = key;
                this.value = value;
            }
            @Override public int compareTo(KeyValueEntry<V> o) { return this.key.compareTo(o.key); }
        }

        public synchronized List<T> getAll() {
            List<KeyValueEntry<T>> sortedItems = new ArrayList<>(count);
            for (int i = 0; i < buckets.length; i++) {
                Node<T> curr = buckets[i];
                while (curr != null) {
                    sortedItems.add(new KeyValueEntry<>(curr.key, curr.value));
                    curr = curr.next;
                }
            }
            Collections.sort(sortedItems);
            List<T> result = new ArrayList<>(sortedItems.size());
            for (KeyValueEntry<T> entry : sortedItems) result.add(entry.value);
            return result;
        }

        public synchronized BucketInfo bucketInfo() {
            List<BucketEntry> bucketEntries = new ArrayList<>();
            for (int i = 0; i < buckets.length; i++) {
                if (buckets[i] != null) {
                    List<String> keys = new ArrayList<>();
                    Node<T> curr = buckets[i];
                    while (curr != null) {
                        keys.add(curr.key);
                        curr = curr.next;
                    }
                    Collections.sort(keys);
                    bucketEntries.add(new BucketEntry(i, keys.size(), keys));
                }
            }
            double load = buckets.length > 0 ? ((double) count) / buckets.length : 0.0;
            return new BucketInfo(count, buckets.length, load, bucketEntries);
        }
    }


    // ========================================================================
    // 8. CUSTOM BINARY MIN-HEAPS
    // ========================================================================

    /**
     * [CUSTOM DATA STRUCTURE: BINARY MIN-HEAP]
     * Prioritizes food donations by earliest expiry time.
     * Tie-broken deterministically by insertionOrder (FIFO).
     */
    public static class DonationExpiryMinHeap {
        public static class DonationHeapNode {
            public int expiryTime;
            public String donationID;
            public int insertionOrder;

            public DonationHeapNode(int expiryTime, String donationID, int insertionOrder) {
                this.expiryTime = expiryTime;
                this.donationID = donationID;
                this.insertionOrder = insertionOrder;
            }
            public DonationHeapNode copy() {
                return new DonationHeapNode(expiryTime, donationID, insertionOrder);
            }
        }

        private final List<DonationHeapNode> heap = new ArrayList<>();
        private int orderCounter = 0;

        private boolean hasHigherPriority(DonationHeapNode a, DonationHeapNode b) {
            if (a.expiryTime != b.expiryTime) return a.expiryTime < b.expiryTime;
            return a.insertionOrder < b.insertionOrder;
        }

        private void heapifyUp(int index) {
            while (index > 0) {
                int parent = (index - 1) / 2;
                if (hasHigherPriority(heap.get(index), heap.get(parent))) {
                    DonationHeapNode temp = heap.get(index);
                    heap.set(index, heap.get(parent));
                    heap.set(parent, temp);
                    index = parent;
                } else break;
            }
        }

        private void heapifyDown(int index) {
            int n = heap.size();
            while (true) {
                int smallest = index;
                int left = 2 * index + 1;
                int right = 2 * index + 2;

                if (left < n && hasHigherPriority(heap.get(left), heap.get(smallest))) smallest = left;
                if (right < n && hasHigherPriority(heap.get(right), heap.get(smallest))) smallest = right;

                if (smallest != index) {
                    DonationHeapNode temp = heap.get(index);
                    heap.set(index, heap.get(smallest));
                    heap.set(smallest, temp);
                    index = smallest;
                } else break;
            }
        }

        public synchronized void push(int expiry, String id) {
            heap.add(new DonationHeapNode(expiry, id, orderCounter++));
            heapifyUp(heap.size() - 1);
        }

        public synchronized DonationHeapNode peek() {
            return heap.isEmpty() ? null : heap.get(0);
        }

        public synchronized DonationHeapNode pop() {
            if (heap.isEmpty()) return null;
            DonationHeapNode result = heap.get(0);
            DonationHeapNode last = heap.remove(heap.size() - 1);
            if (!heap.isEmpty()) {
                heap.set(0, last);
                heapifyDown(0);
            }
            return result;
        }

        public synchronized boolean empty() { return heap.isEmpty(); }
        public synchronized int size() { return heap.size(); }
        public synchronized void clear() { heap.clear(); orderCounter = 0; }

        public synchronized List<DonationHeapNode> toVector() {
            List<DonationHeapNode> copy = new ArrayList<>(heap.size());
            for (DonationHeapNode node : heap) copy.add(node.copy());
            return copy;
        }

        public synchronized DonationExpiryMinHeap makeCopy() {
            DonationExpiryMinHeap cloned = new DonationExpiryMinHeap();
            for (DonationHeapNode node : heap) cloned.heap.add(node.copy());
            cloned.orderCounter = this.orderCounter;
            return cloned;
        }
    }

    /**
     * [CUSTOM DATA STRUCTURE: BINARY MIN-HEAP]
     * Timeline event heap driving the discrete-event simulation.
     */
    public static class EventMinHeap {
        public enum EventType { PICKUP_EVENT, DELIVERY_EVENT }

        public static class SimulationEvent {
            public int eventTime;
            public String deliveryID;
            public EventType eventType;
            public int insertionOrder;

            public SimulationEvent(int time, String id, EventType type, int order) {
                this.eventTime = time;
                this.deliveryID = id;
                this.eventType = type;
                this.insertionOrder = order;
            }
            public SimulationEvent copy() {
                return new SimulationEvent(eventTime, deliveryID, eventType, insertionOrder);
            }
        }

        private final List<SimulationEvent> heap = new ArrayList<>();
        private int nextOrder = 0;

        private boolean hasHigherPriority(SimulationEvent a, SimulationEvent b) {
            if (a.eventTime != b.eventTime) return a.eventTime < b.eventTime;
            return a.insertionOrder < b.insertionOrder;
        }

        private void heapifyUp(int index) {
            while (index > 0) {
                int parent = (index - 1) / 2;
                if (hasHigherPriority(heap.get(index), heap.get(parent))) {
                    SimulationEvent temp = heap.get(index);
                    heap.set(index, heap.get(parent));
                    heap.set(parent, temp);
                    index = parent;
                } else break;
            }
        }

        private void heapifyDown(int index) {
            int size = heap.size();
            while (true) {
                int smallest = index;
                int left = 2 * index + 1;
                int right = 2 * index + 2;

                if (left < size && hasHigherPriority(heap.get(left), heap.get(smallest))) smallest = left;
                if (right < size && hasHigherPriority(heap.get(right), heap.get(smallest))) smallest = right;

                if (smallest != index) {
                    SimulationEvent temp = heap.get(index);
                    heap.set(index, heap.get(smallest));
                    heap.set(smallest, temp);
                    index = smallest;
                } else break;
            }
        }

        public synchronized void push(int time, String deliveryID, EventType type) {
            heap.add(new SimulationEvent(time, deliveryID, type, nextOrder++));
            heapifyUp(heap.size() - 1);
        }

        public synchronized SimulationEvent peek() { return heap.isEmpty() ? null : heap.get(0); }

        public synchronized SimulationEvent pop() {
            if (heap.isEmpty()) return null;
            SimulationEvent result = heap.get(0);
            SimulationEvent last = heap.remove(heap.size() - 1);
            if (!heap.isEmpty()) {
                heap.set(0, last);
                heapifyDown(0);
            }
            return result;
        }

        public synchronized boolean empty() { return heap.isEmpty(); }
        public synchronized int size() { return heap.size(); }
        public synchronized void clear() { heap.clear(); nextOrder = 0; }

        public synchronized List<SimulationEvent> toVector() {
            List<SimulationEvent> copy = new ArrayList<>(heap.size());
            for (SimulationEvent ev : heap) copy.add(ev.copy());
            return copy;
        }
    }


    // ========================================================================
    // 9. CUSTOM FIFO QUEUE
    // ========================================================================

    /**
     * [CUSTOM DATA STRUCTURE: FIFO QUEUE]
     * Handcrafted singly linked FIFO queue with head and tail pointers.
     * Guarantees fair O(1) enqueue and dequeue for unmatched waiting donations.
     */
    public static class FIFOQueue<T> {
        private static class Node<T> {
            T data;
            Node<T> next;
            Node(T data, Node<T> next) {
                this.data = data;
                this.next = next;
            }
        }

        private Node<T> head = null;
        private Node<T> tail = null;
        private int count = 0;

        public synchronized void enqueue(T val) {
            Node<T> newNode = new Node<>(val, null);
            if (tail == null) {
                head = newNode;
                tail = newNode;
            } else {
                tail.next = newNode;
                tail = newNode;
            }
            count++;
        }

        public synchronized T dequeue() {
            if (head == null) return null;
            T data = head.data;
            head = head.next;
            if (head == null) tail = null;
            count--;
            return data;
        }

        public synchronized T front() { return head == null ? null : head.data; }
        public synchronized boolean empty() { return count == 0; }
        public synchronized int size() { return count; }
        public synchronized void clear() { head = null; tail = null; count = 0; }

        public synchronized List<T> toVector() {
            List<T> items = new ArrayList<>(count);
            Node<T> curr = head;
            while (curr != null) {
                items.add(curr.data);
                curr = curr.next;
            }
            return items;
        }
    }


    // ========================================================================
    // 10. GRAPH & DIJKSTRA ALGORITHM
    // ========================================================================

    /**
     * [CUSTOM DATA STRUCTURE: GRAPH]
     * Weighted undirected city road network with Dijkstra's shortest path algorithm.
     */
    public static class LocationGraph {
        public static class Edge {
            public String to;
            public double distance;
            public Edge(String to, double distance) {
                this.to = to;
                this.distance = distance;
            }
        }

        public static class PathResult {
            public double distance;
            public List<String> path;
            public PathResult(double distance, List<String> path) {
                this.distance = distance;
                this.path = path != null ? path : new ArrayList<>();
            }
        }

        public static class GraphEdge implements Comparable<GraphEdge> {
            public String from;
            public String to;
            public double distance;
            public GraphEdge(String from, String to, double distance) {
                this.from = from;
                this.to = to;
                this.distance = distance;
            }
            @Override public int compareTo(GraphEdge o) {
                int c = this.from.compareTo(o.from);
                return c != 0 ? c : this.to.compareTo(o.to);
            }
        }

        private final Map<String, List<Edge>> adjList = new HashMap<>();

        public synchronized void clear() { adjList.clear(); }

        public synchronized void addEdge(String from, String to, double distance) {
            adjList.computeIfAbsent(from, k -> new ArrayList<>()).add(new Edge(to, distance));
            adjList.computeIfAbsent(to, k -> new ArrayList<>()).add(new Edge(from, distance));
        }

        private static class NodeDistance implements Comparable<NodeDistance> {
            final double distance;
            final String location;
            NodeDistance(double distance, String location) {
                this.distance = distance;
                this.location = location;
            }
            @Override public int compareTo(NodeDistance o) {
                return Double.compare(this.distance, o.distance);
            }
        }

        public synchronized double shortestDistance(String source, String destination) {
            if (!adjList.containsKey(source) || !adjList.containsKey(destination)) return -1.0;
            if (source.equals(destination)) return 0.0;

            Map<String, Double> dist = new HashMap<>();
            for (String node : adjList.keySet()) dist.put(node, Double.POSITIVE_INFINITY);

            PriorityQueue<NodeDistance> pq = new PriorityQueue<>();
            dist.put(source, 0.0);
            pq.add(new NodeDistance(0.0, source));

            while (!pq.isEmpty()) {
                NodeDistance top = pq.poll();
                double currentDist = top.distance;
                String currentLoc = top.location;

                if (currentDist > dist.get(currentLoc)) continue;
                if (currentLoc.equals(destination)) return currentDist;

                List<Edge> neighbors = adjList.get(currentLoc);
                if (neighbors != null) {
                    for (Edge neighbor : neighbors) {
                        double newDist = currentDist + neighbor.distance;
                        if (newDist < dist.get(neighbor.to)) {
                            dist.put(neighbor.to, newDist);
                            pq.add(new NodeDistance(newDist, neighbor.to));
                        }
                    }
                }
            }
            return -1.0;
        }

        public synchronized PathResult shortestPath(String source, String destination) {
            if (!adjList.containsKey(source) || !adjList.containsKey(destination)) {
                return new PathResult(-1.0, Collections.emptyList());
            }
            if (source.equals(destination)) {
                return new PathResult(0.0, Collections.singletonList(source));
            }

            Map<String, Double> dist = new HashMap<>();
            Map<String, String> parent = new HashMap<>();
            for (String node : adjList.keySet()) dist.put(node, Double.POSITIVE_INFINITY);

            PriorityQueue<NodeDistance> pq = new PriorityQueue<>();
            dist.put(source, 0.0);
            pq.add(new NodeDistance(0.0, source));

            while (!pq.isEmpty()) {
                NodeDistance top = pq.poll();
                double currentDist = top.distance;
                String currentLoc = top.location;

                if (currentDist > dist.get(currentLoc)) continue;

                if (currentLoc.equals(destination)) {
                    List<String> path = new ArrayList<>();
                    String curr = destination;
                    while (!curr.equals(source)) {
                        path.add(curr);
                        curr = parent.get(curr);
                    }
                    path.add(source);
                    Collections.reverse(path);
                    return new PathResult(currentDist, path);
                }

                List<Edge> neighbors = adjList.get(currentLoc);
                if (neighbors != null) {
                    for (Edge neighbor : neighbors) {
                        double newDist = currentDist + neighbor.distance;
                        if (newDist < dist.get(neighbor.to)) {
                            dist.put(neighbor.to, newDist);
                            parent.put(neighbor.to, currentLoc);
                            pq.add(new NodeDistance(newDist, neighbor.to));
                        }
                    }
                }
            }
            return new PathResult(-1.0, Collections.emptyList());
        }

        public synchronized List<String> getNodes() {
            List<String> nodes = new ArrayList<>(adjList.keySet());
            Collections.sort(nodes);
            return nodes;
        }

        public synchronized List<GraphEdge> getUndirectedEdges() {
            List<GraphEdge> edges = new ArrayList<>();
            for (Map.Entry<String, List<Edge>> entry : adjList.entrySet()) {
                String from = entry.getKey();
                for (Edge edge : entry.getValue()) {
                    if (from.compareTo(edge.to) < 0) {
                        edges.add(new GraphEdge(from, edge.to, edge.distance));
                    }
                }
            }
            Collections.sort(edges);
            return edges;
        }

        public synchronized Map<String, List<Edge>> getAdjacencyList() {
            Map<String, List<Edge>> sortedMap = new HashMap<>();
            for (Map.Entry<String, List<Edge>> entry : adjList.entrySet()) {
                List<Edge> neighbors = new ArrayList<>(entry.getValue());
                neighbors.sort(Comparator.comparing(e -> e.to));
                sortedMap.put(entry.getKey(), neighbors);
            }
            return sortedMap;
        }
    }


    // ========================================================================
    // 11. CENTRAL NETWORK STATE
    // ========================================================================

    /**
     * [AGGREGATION] Central state aggregating all five custom RecordStores,
     * min-heaps, waiting queue, location graph, and simulation clock.
     */
    public static class NetworkState {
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

        public static String normalizeFoodType(String food) {
            return food != null ? food.trim().toLowerCase(Locale.US) : "";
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

            seedGraph();

            // Demo Donors
            Donor d1 = new Donor(idGenerator.generateID("D"), "Demo Donor 1", "9876543210", "L001");
            Donor d2 = new Donor(idGenerator.generateID("D"), "Demo Donor 2", "9876543211", "L003");
            donorStore.insert(d1.getDonorID(), d1);
            donorStore.insert(d2.getDonorID(), d2);

            // Demo Receivers
            Receiver r1 = new NGO(idGenerator.generateID("R"), "Helping Hands", "9876543212", "L002",
                    normalizeFoodType("Rice"), 4.0, NeedPriority.HIGH);
            Receiver r2 = new NGO(idGenerator.generateID("R"), "Food Care", "9876543213", "L003",
                    normalizeFoodType("Rice"), 3.0, NeedPriority.NORMAL);
            receiverStore.insert(r1.getReceiverID(), r1);
            receiverStore.insert(r2.getReceiverID(), r2);

            // Demo Volunteers
            Volunteer v1 = new Volunteer(idGenerator.generateID("V"), "Demo Volunteer 1", "9876543214", "L001", 90);
            Volunteer v2 = new Volunteer(idGenerator.generateID("V"), "Demo Volunteer 2", "9876543215", "L004", 0);
            volunteerStore.insert(v1.getVolunteerID(), v1);
            volunteerStore.insert(v2.getVolunteerID(), v2);

            // Demo Food Donation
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


    // ========================================================================
    // 12. VOLUNTEER FEASIBILITY SERVICE
    // ========================================================================

    /**
     * Assesses 3-leg volunteer feasibility:
     * 1. Volunteer Current Location -> Donor (Pickup Travel)
     * 2. Donor -> Receiver (Delivery Travel)
     * Distinguishes Case A (expires before pickup), Case B (expires during delivery), Case C (feasible).
     */
    public static class FeasibilityService {
        private final NetworkState state;

        public FeasibilityService(NetworkState state) {
            this.state = state;
        }

        public static int calculateTravelTime(double distanceKm) {
            if (distanceKm < 0) return -1;
            double timeHours = distanceKm / NetworkState.VOLUNTEER_SPEED;
            return (int) Math.ceil(timeHours * 60.0);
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
                if (volunteer.getFreeAt() > currentTime) continue;
                availableCount++;

                double pickupDistance = state.locationGraph.shortestDistance(volunteer.getCurrentLocation(), donor.getLocationId());
                if (pickupDistance < 0) continue;
                routedCount++;

                int pickupTime = calculateTravelTime(pickupDistance);
                int totalTime = pickupTime + deliveryTime;
                int reachDonorTime = currentTime + pickupTime;
                int deliveryCompletionTime = currentTime + totalTime;

                if (reachDonorTime <= donation.getExpiryTime()) anyPickupBeforeExpiry = true;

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

        // [COMPILE-TIME POLYMORPHISM: METHOD OVERLOADING]
        public FeasibilityAssessment findFeasibleVolunteer(FoodDonation donation, Receiver receiver) {
            return assessVolunteerFeasibility(donation, receiver);
        }

        public String findFeasibleVolunteer(FoodDonation donation, Receiver receiver, int[] totalTravelMinutesOut) {
            FeasibilityAssessment a = assessVolunteerFeasibility(donation, receiver);
            if (a.status == FeasibilityStatus.FEASIBLE) {
                if (totalTravelMinutesOut != null && totalTravelMinutesOut.length > 0) totalTravelMinutesOut[0] = a.totalTravelMinutes;
                return a.volunteerID;
            }
            if (totalTravelMinutesOut != null && totalTravelMinutesOut.length > 0) totalTravelMinutesOut[0] = 0;
            return "";
        }
    }


    // ========================================================================
    // 13. GREEDY ALLOCATION SERVICE
    // ========================================================================

    /**
     * Greedy multi-criteria matching algorithm executing:
     * FinalScore = (0.40 * Priority) + (0.35 * QuantityFit) + (0.25 * Closeness)
     * Evaluates candidate receivers, builds step-by-step traces, schedules events, and queues leftovers.
     */
    public static class AllocationService {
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
                closenessScore = Math.max(0.0, 1.0 - (distanceKm / maxDistanceKm));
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

            CandidateHolder(Receiver r, double d, String v, int t) {
                this.receiver = r;
                this.distance = d;
                this.volunteerID = v;
                this.totalTravelMinutes = t;
            }
        }

        public Receiver selectBestReceiverWithTrace(
                FoodDonation donation,
                List<ReceiverCandidateTrace> candidatesTrace,
                List<SkippedReceiverTrace> skippedTrace,
                double[] selectedScoreOut) {

            candidatesTrace.clear();
            skippedTrace.clear();
            if (selectedScoreOut != null && selectedScoreOut.length > 0) selectedScoreOut[0] = -1.0;

            Donor donor = state.donorStore.find(donation.getDonorID());
            if (donor == null) return null;

            List<CandidateHolder> candidates = new ArrayList<>();
            double maxDistance = 0.0;

            for (Receiver receiver : state.receiverStore.getAll()) {
                double allocationQty = Math.min(donation.getRemainingQty(), receiver.getRemainingNeedQty());

                if (allocationQty < NetworkState.MIN_FOOD_QTY) {
                    skippedTrace.add(new SkippedReceiverTrace(receiver.getReceiverID(), receiver.getName(),
                            receiver.getReceiverType(), "below minimum quantity"));
                    continue;
                }

                if (!receiver.canAccept(donation.getFoodType(), allocationQty, donation.isReadyToEat())) {
                    String reason = "food type mismatch";
                    if (donation.getFoodType().equalsIgnoreCase(receiver.getFoodType()) &&
                            "Street Spot".equals(receiver.getReceiverType()) && !donation.isReadyToEat()) {
                        reason = "requires ready-to-eat food";
                    }
                    skippedTrace.add(new SkippedReceiverTrace(receiver.getReceiverID(), receiver.getName(),
                            receiver.getReceiverType(), reason));
                    continue;
                }

                double distance = state.locationGraph.shortestDistance(donor.getLocationId(), receiver.getLocationId());
                if (distance < 0) {
                    skippedTrace.add(new SkippedReceiverTrace(receiver.getReceiverID(), receiver.getName(),
                            receiver.getReceiverType(), "no route"));
                    continue;
                }

                FeasibilityAssessment assessment = feasibilityService.assessVolunteerFeasibility(donation, receiver);
                if (assessment.status != FeasibilityStatus.FEASIBLE) {
                    skippedTrace.add(new SkippedReceiverTrace(receiver.getReceiverID(), receiver.getName(),
                            receiver.getReceiverType(), assessment.reason));
                    continue;
                }

                candidates.add(new CandidateHolder(receiver, distance, assessment.volunteerID, assessment.totalTravelMinutes));
                maxDistance = Math.max(maxDistance, distance);
            }

            if (candidates.isEmpty()) return null;

            Receiver bestReceiver = null;
            double highestScore = -1.0;

            for (CandidateHolder cand : candidates) {
                ScoreBreakdown breakdown = calculateReceiverScoreBreakdown(
                        cand.receiver, donation.getRemainingQty(), cand.distance, maxDistance);

                candidatesTrace.add(new ReceiverCandidateTrace(
                        cand.receiver.getReceiverID(), cand.receiver.getName(), cand.receiver.getReceiverType(),
                        cand.receiver.getLocationId(), cand.distance, cand.volunteerID, cand.totalTravelMinutes, breakdown));

                if (breakdown.finalScore > highestScore) {
                    highestScore = breakdown.finalScore;
                    bestReceiver = cand.receiver;
                }
            }

            if (selectedScoreOut != null && selectedScoreOut.length > 0) selectedScoreOut[0] = highestScore;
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

            if (state.simulationClock.getNow() >= donation.getExpiryTime() || donation.getStatus() == DonationStatus.EXPIRED) {
                donation.setStatus(DonationStatus.EXPIRED);
                result.status = "EXPIRED";
                result.message = "Donation " + donationID + " has expired and cannot be allocated.";
                return result;
            }

            if (donation.getStatus() == DonationStatus.FULLY_ALLOCATED || donation.getRemainingQty() < NetworkState.MIN_FOOD_QTY) {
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
                Receiver receiver = selectBestReceiverWithTrace(donation, round.candidates, round.skipped, selectedScore);
                round.selectedScore = selectedScore[0];

                if (receiver == null) {
                    String noteMsg = "No eligible receiver available.";
                    boolean hasCaseA = false;
                    boolean hasCaseB = false;
                    boolean hasNoVol = false;

                    for (SkippedReceiverTrace sk : round.skipped) {
                        if (sk.reason.contains("Food will expire before the volunteer reaches")) hasCaseA = true;
                        else if (sk.reason.contains("Food will expire before reaching the receiver")) hasCaseB = true;
                        else if (sk.reason.contains("No available volunteer") || sk.reason.contains("No volunteer currently available")) hasNoVol = true;
                    }

                    if (hasCaseA && !hasCaseB) noteMsg = "Food will expire before the volunteer reaches the donor for pickup.";
                    else if (hasCaseB && !hasCaseA) noteMsg = "Food will expire before reaching the receiver. The delivery cannot be completed within the food's expiry time.";
                    else if (hasCaseA && hasCaseB) noteMsg = "Food will expire before pickup or delivery can be completed within the food's expiry time.";
                    else if (hasNoVol) noteMsg = "No available volunteer can accept deliveries at this time.";
                    else if (!round.skipped.isEmpty()) noteMsg = "No eligible receiver available: " + round.skipped.get(0).reason + ".";

                    round.note = noteMsg;
                    result.rounds.add(round);
                    break;
                }

                round.selectedReceiverID = receiver.getReceiverID();
                round.selectedReceiverName = receiver.getName();

                FeasibilityAssessment assessment = feasibilityService.assessVolunteerFeasibility(donation, receiver);
                if (assessment.status != FeasibilityStatus.FEASIBLE || assessment.volunteerID.isEmpty()) {
                    round.note = assessment.reason.isEmpty() ? ("No feasible volunteer available for " + receiver.getName() + ".") : assessment.reason;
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

                state.deliveryStore.insert(delivery.getDeliveryID(), delivery);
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

                state.logEvent("Delivery " + delivery.getDeliveryID() + " created for donation " + donationID +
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
                result.message = "Created " + result.deliveriesCreated.size() + " delivery(s) for donation " + donationID + ".";
            }
            return result;
        }

        public synchronized AllocationResult allocateMostUrgentDonation() {
            DonationExpiryMinHeap heapCopy = state.donationExpiryHeap.makeCopy();
            while (!heapCopy.empty()) {
                DonationExpiryMinHeap.DonationHeapNode node = heapCopy.pop();
                if (node == null) break;

                FoodDonation d = state.donationStore.find(node.donationID);
                if (d == null || d.getStatus() == DonationStatus.EXPIRED || d.getStatus() == DonationStatus.FULLY_ALLOCATED) continue;
                if (state.simulationClock.getNow() >= d.getExpiryTime() || d.getRemainingQty() < NetworkState.MIN_FOOD_QTY) continue;

                return allocateDonationById(d.getDonationID());
            }

            AllocationResult emptyResult = new AllocationResult();
            emptyResult.eligible = false;
            emptyResult.message = "No eligible donations available for allocation.";
            return emptyResult;
        }

        // [COMPILE-TIME POLYMORPHISM: METHOD OVERLOADING]
        public synchronized AllocationResult allocate() {
            return allocateMostUrgentDonation();
        }

        public synchronized AllocationResult allocate(String donationID) {
            if (donationID == null || donationID.trim().isEmpty()) return allocateMostUrgentDonation();
            return allocateDonationById(donationID.trim());
        }

        public synchronized WaitingPassResult runWaitingQueuePass(String triggerReason) {
            WaitingPassResult pass = new WaitingPassResult();
            int initialCount = state.waitingQueue.size();
            if (initialCount == 0) return pass;

            state.logEvent("Auto-match pass started (" + triggerReason + "), checking " + initialCount + " waiting donation(s).");
            for (int i = 0; i < initialCount; ++i) {
                String donationID = state.waitingQueue.dequeue();
                if (donationID == null) break;
                pass.checkedCount++;

                FoodDonation donation = state.donationStore.find(donationID);
                if (donation != null) donation.setInWaitingQueue(false);

                if (donation == null || donation.getStatus() == DonationStatus.EXPIRED ||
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


    // ========================================================================
    // 14. DISCRETE-EVENT SIMULATION SERVICE
    // ========================================================================

    public static class SimulationService {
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

                if (!deliveryReady && !expiryReady) break;

                if (deliveryReady && (!expiryReady || nextDelivery.eventTime <= nextExpiry.expiryTime)) {
                    EventMinHeap.SimulationEvent event = state.eventHeap.pop();

                    if (event.eventTime > state.simulationClock.getNow()) {
                        state.simulationClock.advanceBy(event.eventTime - state.simulationClock.getNow());
                    }

                    Delivery delivery = state.deliveryStore.find(event.deliveryID);
                    if (delivery == null) continue;

                    if (event.eventType == EventMinHeap.EventType.PICKUP_EVENT) {
                        if (delivery.getStatus() == DeliveryStatus.ASSIGNED) {
                            delivery.setStatus(DeliveryStatus.PICKED_UP);
                            state.logEvent("Delivery " + delivery.getDeliveryID() + " picked up.");
                            producedEvents.add("[EVENT] Delivery " + delivery.getDeliveryID() + " has been PICKED UP!");
                        }
                    } else if (event.eventType == EventMinHeap.EventType.DELIVERY_EVENT) {
                        if (delivery.getStatus() == DeliveryStatus.PICKED_UP) {
                            delivery.setStatus(DeliveryStatus.DELIVERED);
                            state.totalKgDelivered += delivery.getQty();
                            state.logEvent("Delivery " + delivery.getDeliveryID() + " delivered.");

                            Volunteer volunteer = state.volunteerStore.find(delivery.getVolunteerID());
                            Receiver receiver = state.receiverStore.find(delivery.getReceiverID());
                            if (volunteer != null && receiver != null) {
                                volunteer.setCurrentLocation(receiver.getLocationId());
                            }

                            producedEvents.add("[EVENT] Delivery " + delivery.getDeliveryID() + " has been DELIVERED!");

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
                    if (donation != null && donation.getRemainingQty() > 0 &&
                            donation.getStatus() != DonationStatus.FULLY_ALLOCATED &&
                            donation.getStatus() != DonationStatus.EXPIRED) {

                        donation.setStatus(DonationStatus.EXPIRED);
                        state.totalKgWasted += donation.getRemainingQty();
                        state.logEvent("Donation " + donation.getDonationID() + " expired. Wasted: " +
                                NetworkState.formatKg(donation.getRemainingQty()) + " kg.");

                        producedEvents.add("[EXPIRY EVENT] Donation " + donation.getDonationID() +
                                " has EXPIRED! (Wasted: " + NetworkState.formatKg(donation.getRemainingQty()) + " kg)");
                    }
                }
            }

            int remainingMinutes = targetTime - state.simulationClock.getNow();
            if (remainingMinutes > 0) state.simulationClock.advanceBy(remainingMinutes);

            return producedEvents;
        }

        public synchronized List<String> advanceToNextEvent() {
            List<String> allEvents = new ArrayList<>();
            while (true) {
                int nextTime = -1;
                if (!state.eventHeap.empty()) nextTime = state.eventHeap.peek().eventTime;

                DonationExpiryMinHeap.DonationHeapNode nextExpiry = state.donationExpiryHeap.peek();
                if (nextExpiry != null) {
                    if (nextTime == -1 || nextExpiry.expiryTime < nextTime) nextTime = nextExpiry.expiryTime;
                }

                if (nextTime == -1) break;

                int targetTime = Math.max(nextTime, state.simulationClock.getNow());
                allEvents.addAll(processEventsUntil(targetTime));
                if (!allEvents.isEmpty()) break;
                if (state.eventHeap.empty() && state.donationExpiryHeap.empty()) break;
            }
            return allEvents;
        }
    }


    // ========================================================================
    // 15. NOTIFICATION SERVICE
    // ========================================================================

    public static class NotificationService implements Notifiable {
        private final NetworkState state;
        public NotificationService(NetworkState state) { this.state = state; }

        @Override public void onEvent(String message) { state.logEvent(message); }
        @Override public void onDeliveryStatusChanged(String deliveryID, String oldStatus, String newStatus) {
            state.logEvent(String.format("Delivery %s transitioned from %s to %s", deliveryID, oldStatus, newStatus));
        }
        @Override public void onDonationExpired(String donationID, double wastedKg) {
            state.logEvent(String.format("Alert: Donation %s expired! Wasted: %s kg", donationID, NetworkState.formatKg(wastedKg)));
        }
    }


    // ========================================================================
    // 16. SUPPORTING UTILITIES
    // ========================================================================

    public static class Clock {
        private int now = 0;
        public synchronized int getNow() { return now; }
        public synchronized boolean advanceBy(int minutes) {
            if (minutes <= 0) return false;
            this.now += minutes;
            return true;
        }
        public synchronized void reset() { this.now = 0; }

        public static String formatTime(int minutes) {
            int totalMinutes = 14 * 60 + minutes;
            int day = totalMinutes / 1440 + 1;
            int hour = (totalMinutes / 60) % 24;
            int minute = totalMinutes % 60;
            return String.format("Day %d, %02d:%02d", day, hour, minute);
        }

        public synchronized String getFormattedTime() { return formatTime(this.now); }
    }

    public static class IDGenerator {
        private final Map<String, Integer> counters = new HashMap<>();
        public synchronized String generateID(String prefix) {
            int nextVal = counters.getOrDefault(prefix, 0) + 1;
            counters.put(prefix, nextVal);
            return String.format("%s%03d", prefix, nextVal);
        }
        public synchronized void reset() { counters.clear(); }
    }


    // ========================================================================
    // 17. MAIN PRESENTATION DEMONSTRATION
    // ========================================================================

    public static void main(String[] args) {
        System.out.println("================================================================================");
        System.out.println("          SMART FOOD REDISTRIBUTION NETWORK — JAVA LAB DEMONSTRATION");
        System.out.println("================================================================================");
        System.out.println("Demonstrating Core OOP Concepts & Handcrafted Data Structures in Action:\n");

        // Step 1: Initialize System State and Seed Demonstration Data
        NetworkState state = new NetworkState();
        state.seedDemoData();

        FeasibilityService feasibility = new FeasibilityService(state);
        AllocationService allocation = new AllocationService(state, feasibility);
        SimulationService simulation = new SimulationService(state, allocation);
        NotificationService notification = new NotificationService(state);

        System.out.println("--- 1. SYSTEM ENTITIES & INHERITANCE HIERARCHY ---");
        System.out.println("Base Class: User (abstract)");
        System.out.println("Subclasses: Donor, Volunteer, Receiver (abstract)");
        System.out.println("Receiver Subclasses: NGO, CommunityKitchen, StreetSpot\n");

        for (Donor d : state.donorStore.getAll()) {
            System.out.printf(" [Donor] ID: %s | Name: %-15s | Location: %s | Type: %s%n",
                    d.getDonorID(), d.getName(), d.getLocationId(), d.getUserType());
        }
        for (Receiver r : state.receiverStore.getAll()) {
            System.out.printf(" [Receiver] ID: %s | Name: %-15s | Location: %s | Type: %-17s | Priority: %s | Food: %s (Need: %.1f kg)%n",
                    r.getReceiverID(), r.getName(), r.getLocationId(), r.getReceiverType(),
                    r.getNeedPriority().getText(), r.getFoodType(), r.getRemainingNeedQty());
        }
        for (Volunteer v : state.volunteerStore.getAll()) {
            System.out.printf(" [Volunteer] ID: %s | Name: %-15s | Location: %s | Status: %s%n",
                    v.getVolunteerID(), v.getName(), v.getCurrentLocation(), v.getStatusString());
        }

        // Step 2: Custom Hash Table Inspection
        System.out.println("\n--- 2. CUSTOM DATA STRUCTURE: SEPARATE-CHAINING HASH TABLE (RecordStore) ---");
        RecordStore.BucketInfo bucketInfo = state.receiverStore.bucketInfo();
        System.out.printf("Total Receiver Records: %d | Hash Table Buckets: %d | Load Factor: %.2f%n",
                bucketInfo.size, bucketInfo.bucketCount, bucketInfo.loadFactor);
        for (RecordStore.BucketEntry b : bucketInfo.buckets) {
            System.out.printf("  Bucket [%02d] -> Chain Length: %d | Keys: %s%n", b.index, b.chainLength, b.keys);
        }

        // Step 3: Weighted Graph & Dijkstra Shortest Path Algorithm
        System.out.println("\n--- 3. GRAPH ROAD NETWORK & DIJKSTRA'S ALGORITHM ---");
        LocationGraph.PathResult path = state.locationGraph.shortestPath("L001", "L005");
        int travelTime = FeasibilityService.calculateTravelTime(path.distance);
        System.out.printf("Shortest route from L001 to L005:%n");
        System.out.printf("  Distance: %.1f km | Travel Time @ %.0f km/h: %d minutes%n",
                path.distance, NetworkState.VOLUNTEER_SPEED, travelTime);
        System.out.printf("  Optimal Path: %s%n", String.join(" -> ", path.path));

        // Step 4: Register a New Food Donation into Custom Min-Heap
        System.out.println("\n--- 4. FOOD DONATION REGISTRATION & BINARY MIN-HEAP ---");
        FoodDonation freshDonation = new FoodDonation(
                state.idGenerator.generateID("F"),
                "D001",
                "rice",
                12.0,
                state.simulationClock.getNow() + 180, // Expiry in 3 hours
                false
        );
        state.donationStore.insert(freshDonation.getDonationID(), freshDonation);
        state.donationExpiryHeap.push(freshDonation.getExpiryTime(), freshDonation.getDonationID());
        System.out.printf("Registered Donation %s: %.1f kg %s from Donor %s (Expires: %s)%n",
                freshDonation.getDonationID(), freshDonation.getTotalQty(), freshDonation.getFoodType(),
                freshDonation.getDonorID(), Clock.formatTime(freshDonation.getExpiryTime()));
        System.out.printf("Binary Min-Heap Top: %s (Earliest Expiry: %s)%n",
                state.donationExpiryHeap.peek().donationID,
                Clock.formatTime(state.donationExpiryHeap.peek().expiryTime));

        // Step 5: Multi-Criteria Greedy Matching & Allocation Trace
        System.out.println("\n--- 5. MULTI-CRITERIA GREEDY MATCHING ALGORITHM ---");
        System.out.println("Formula: Score = (0.40 * Priority) + (0.35 * QuantityFit) + (0.25 * Closeness)");
        AllocationResult allocResult = allocation.allocateDonationById(freshDonation.getDonationID());

        for (AllocationRoundTrace round : allocResult.rounds) {
            System.out.printf("%nRound %d: Remaining Food: %.1f kg%n", round.roundNumber, round.remainingDonationQty);
            System.out.println("  Candidate Receivers Scored:");
            for (ReceiverCandidateTrace c : round.candidates) {
                System.out.printf("    * %-15s | Dist: %4.1f km | Volunteer: %s (%2d min) | P: %.2f, Q: %.2f, C: %.2f => Score: %.3f%n",
                        c.receiverName, c.distanceKm, c.volunteerID, c.travelMinutes,
                        c.score.priorityScore, c.score.quantityFit, c.score.closenessScore, c.score.finalScore);
            }
            if (round.delivery.created) {
                System.out.printf("  >> WINNER: %s (Score: %.3f)%n", round.selectedReceiverName, round.selectedScore);
                System.out.printf("     Delivery %s: Assigned %.1f kg to %s via Volunteer %s (Pickup: %s, Delivery: %s)%n",
                        round.delivery.deliveryID, round.delivery.qty, round.delivery.receiverName,
                        round.delivery.volunteerID, round.delivery.pickupTimeFormatted, round.delivery.completionTimeFormatted);
            }
        }

        // Step 6: Discrete-Event Simulation Timeline
        System.out.println("\n--- 6. DISCRETE-EVENT SIMULATION & TIMELINE ---");
        System.out.printf("Current Simulation Clock: %s%n", state.simulationClock.getFormattedTime());
        System.out.println("Advancing simulation clock by 60 minutes to process upcoming pickup and delivery events...");

        List<String> events = simulation.processEventsUntil(state.simulationClock.getNow() + 60);
        for (String ev : events) {
            System.out.println("  " + ev);
        }

        System.out.printf("%nSimulation Clock Now: %s%n", state.simulationClock.getFormattedTime());
        System.out.printf("Total Kilograms Delivered: %.1f kg%n", state.totalKgDelivered);
        System.out.printf("Total Kilograms Wasted:    %.1f kg%n", state.totalKgWasted);

        // Step 7: Jump to Next Event (Expiry Handling Demonstration)
        System.out.println("\n--- 7. JUMP TO NEXT EVENT (DONATION EXPIRY DEMO) ---");
        System.out.println("Executing advance-next-event to jump directly to the next scheduled event...");
        List<String> nextEvents = simulation.advanceToNextEvent();
        for (String ev : nextEvents) {
            System.out.println("  " + ev);
        }
        System.out.printf("Simulation Clock Now: %s%n", state.simulationClock.getFormattedTime());
        System.out.printf("Updated Wasted Counter: %.1f kg%n", state.totalKgWasted);

        System.out.println("\n================================================================================");
        System.out.println("                      ALL DEMONSTRATION TESTS COMPLETED!");
        System.out.println("================================================================================");
    }
}
