# Smart Food Redistribution Network — Java & OOP Lab Viva Cheat Sheet

This document maps every requirement from your official Java Synopsis (`Smart_Food_Redistribution_Network_Java_OOP_Final.docx`) directly to the Java backend files, classes, methods, and concepts.

---

## 1. Quick Viva Mapping Table (Official Synopsis Concepts)

| Java / OOP Concept | Implemented In | How to Explain in Viva |
|---|---|---|
| **Classes & Objects** | `com.smartfood.models.*` | Real-world entities modeled as Java classes: `Donor`, `Volunteer`, `FoodDonation`, `Delivery`, `Location`. |
| **Encapsulation** | All models in `com.smartfood.models` | Private attributes (`id`, `phone`, `remainingQty`, `status`), accessed exclusively via public getters/setters with strict validation (e.g., throwing `IllegalArgumentException` on negative quantities or invalid status transitions). |
| **Inheritance** | `User.java`, `Donor.java`, `Volunteer.java`, `Receiver.java`, `NGO.java`, `CommunityKitchen.java`, `StreetSpot.java` | Common base `abstract class User` holds `id`, `name`, `phone`, `locationId`. `Donor`, `Volunteer`, and `Receiver` extend `User`. Subclasses `NGO`, `CommunityKitchen`, and `StreetSpot` extend `Receiver`. |
| **Runtime Polymorphism (Overriding)** | Subclasses of `User` and `Receiver` | Overridden methods: `getUserType()` returns `"Donor"`, `"Volunteer"`, `"Receiver"`. `getReceiverType()` returns `"NGO"`, `"Community Kitchen"`, `"Street Spot"`. `canAccept(...)` overrides acceptance rules (`StreetSpot` requires `readyToEat == true`). |
| **Compile-time Polymorphism (Overloading)** | `AllocationService.java`, `FeasibilityService.java`, constructors | Overloaded `allocate()` (most urgent vs. specific donation ID); overloaded `findFeasibleVolunteer()` (returns assessment vs. returns volunteer ID and fills travel time array). |
| **Abstraction** | `User.java`, `Receiver.java` | Declared `abstract` with abstract methods (`getUserType()`, `getReceiverType()`, `canAccept()`) that enforce contracts while preventing direct instantiation of incomplete base concepts. |
| **Interfaces** | `com.smartfood.interfaces.*` | 1. `Matchable`: contract for receiver food matching (`canAccept`, `getRemainingNeed`, `getTargetFoodType`).<br>2. `Trackable`: contract for items with lifecycle tracking (`getTrackingID`, `getStatusString`, `getCurrentLocationId`).<br>3. `Notifiable`: event-driven notification handlers (`onEvent`, `onDeliveryStatusChanged`, `onDonationExpired`). |
| **Constructors** | All models | Explicit parameterized constructors, chained with `super(...)` to ensure defensive object initialization. |
| **Composition & Aggregation** | Models & Services | **Aggregation**: `NetworkState` manages collections of independent donors, receivers, and volunteers.<br>**Composition**: `Delivery` tightly encapsulates delivery route, timing, and quantities; `AllocationRoundTrace` composes candidates, skipped traces, and score breakdowns. |
| **Exception Handling** | `com.smartfood.exceptions.*` | Custom checked exceptions: `ValidationException`, `RecordNotFoundException`, `AllocationException`, `InvalidLocationException`, `InvalidDonationException`. Handled gracefully in HTTP API returning HTTP 400 with `{"error": "message"}` without crashing the server. |
| **Collections & String Handling** | `com.smartfood.utils.*`, `NetworkState.java` | Standard collections (`ArrayList`, `HashMap`) used for supporting tasks (Dijkstra visited/parent maps, counters, event logs, JSON serialization). String normalization (`trim`, lowercase food matching, phone validation regex, simulation clock time formatting). |
| **Custom Data Structures** | `com.smartfood.datastructures.*` | Handcrafted data structures genuine from scratch: `RecordStore` (separate-chaining hash table with rolling hash and relinking rehash), `DonationExpiryMinHeap`, `EventMinHeap`, `FIFOQueue` (singly-linked queue), `LocationGraph` (weighted graph with Dijkstra). |
| **Packages & Architecture** | `com.smartfood.*` | Clean package separation: `models`, `interfaces`, `datastructures`, `services`, `server`, `exceptions`, `utils`. |
| **Object Lifecycle / Garbage Collection** | Whole project | Automatic JVM garbage collection cleanly handles unlinked nodes in `RecordStore` and `FIFOQueue`, preventing the memory leaks inherent in C++ pointers. |

---

## 2. Five Handcrafted Data Structures & Time Complexities

| Data Structure | Class Name | Purpose | Time Complexity |
|---|---|---|---|
| **Separate-Chaining Hash Table** | `RecordStore<T>` | Stores Donors, Receivers, Volunteers, Donations, Deliveries | **O(1)** average (`insert`, `find`, `update`, `remove`); **O(n)** worst-case; **O(n log n)** for deterministic `getAll()`. |
| **Binary Min-Heap (Donation Expiry)** | `DonationExpiryMinHeap` | Prioritizes earliest expiring donation with insertion-order tie-breaker | **O(log n)** `push`/`pop`; **O(1)** `peek`. |
| **Binary Min-Heap (Simulation Events)** | `EventMinHeap` | Drives discrete-event simulation timeline (Pickups & Deliveries) | **O(log n)** `push`/`pop`; **O(1)** `peek`. |
| **Singly-Linked FIFO Queue** | `FIFOQueue<T>` | Manages waiting donations for retry and automated rematching | **O(1)** `enqueue`, `dequeue`, `front`. |
| **Weighted Undirected Graph** | `LocationGraph` | Models city road network (10 nodes, 12 edges) and Dijkstra shortest path | **O((V + E) log V)** using Min-Priority Queue. |

---

## 3. Seven High-Scoring Viva Answers

### Q1. How does the User inheritance hierarchy demonstrate abstraction and polymorphism?
**Answer**: `User` is an `abstract class` holding universal user identity attributes (`id`, `name`, `phone`, `locationId`) and declaring `public abstract String getUserType()`. `Donor`, `Volunteer`, and `Receiver` extend `User`, providing concrete implementations. Furthermore, `Receiver` is an abstract subclass extending `User` and implementing `Matchable`, which branches into `NGO`, `CommunityKitchen`, and `StreetSpot`. When evaluating candidate receivers, the matching engine calls `receiver.canAccept(...)`, which executes the overridden logic of the concrete subclass at runtime without needing type casting.

### Q2. Why did you use interfaces (`Matchable`, `Trackable`, `Notifiable`) instead of only abstract classes?
**Answer**: Java does not support multiple class inheritance. Interfaces allow independent behavioral contracts to be implemented across different class hierarchies. For example, `Delivery` and `Volunteer` both implement `Trackable` even though they come from different conceptual domains. `FoodDonation` implements `Trackable`, while `Receiver` implements `Matchable`. `NotificationService` implements `Notifiable`, decoupling simulation event producers from the event logging sink.

### Q3. How does `RecordStore` handle collisions, and what is unique about its `rehash()` method?
**Answer**: `RecordStore<T>` is a custom separate-chaining hash table. Each bucket is the head of a singly linked list (`Node<T>`). When two keys hash to the same bucket index via polynomial rolling hash ($h = h \times 31 + c \pmod{\text{bucketCount}}$), the new node is prepended to that bucket's list. When load factor $\lambda > 0.75$, `rehash()` doubles the bucket array and **relinks the existing `Node<T>` references** into the new array without creating new node objects.

### Q4. How does `DonationExpiryMinHeap` prevent corruption of expiry tracking during greedy matching?
**Answer**: In `allocateMostUrgentDonation()`, we need to peek and potentially skip donations that are already expired, fully allocated, or below minimum delivery quantity. If we popped directly from the primary heap, those donations would be permanently lost from future lifecycle expiry tracking. Therefore, `DonationExpiryMinHeap.makeCopy()` creates an independent heap copy to find the first eligible urgent donation, leaving the master heap intact.

### Q5. What is the Greedy Receiver Scoring formula and how does it balance fairness and efficiency?
**Answer**:
$$\text{Score} = (0.40 \times \text{Priority}) + (0.35 \times \text{QuantityFit}) + (0.25 \times \text{Closeness})$$
- **Priority (40%)**: Normalized value ($\text{Normal}=0.0$, $\text{High}=0.5$, $\text{Emergency}=1.0$), ensuring emergency shelters receive urgent attention.
- **Quantity Fit (35%)**: $\frac{\min(\text{need}, \text{donation})}{\text{donation}}$, favoring receivers that maximize single-trip food utilization.
- **Closeness (25%)**: $1.0 - \frac{\text{distance}}{\text{maxDistance}}$, minimizing volunteer travel distance.

### Q6. How does the 3-Leg Volunteer Feasibility Assessment work?
**Answer**:
Before assigning a volunteer, the system verifies whether:
1. `Volunteer Current Location` $\to$ `Donor Location` (pickup travel time)
2. `Donor Location` $\to$ `Receiver Location` (delivery travel time)
It classifies non-feasible cases into:
- **Case A (`EXPIRES_BEFORE_PICKUP`)**: The food expires before the volunteer can reach the donor.
- **Case B (`EXPIRES_DURING_DELIVERY`)**: The pickup succeeds, but food expires en route to the receiver.
- **Case C (`FEASIBLE`)**: Both legs finish before the food expiry minute.

### Q7. How does the Java backend interact with the existing frontend without any changes to the HTML/JS?
**Answer**:
The Java backend embeds Java's built-in `com.sun.net.httpserver.HttpServer` on `127.0.0.1:8080`. It serves the original static frontend assets (`index.html`, `style.css`, `app.js`) via `StaticFileHandler` from the `./web` folder and exposes all 15 REST endpoints matching the exact JSON schemas, field names, and status codes expected by the frontend's vanilla JavaScript `fetch()` calls.
