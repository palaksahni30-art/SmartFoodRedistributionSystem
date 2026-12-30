# Smart Food Redistribution Network — Single-File Java Presentation Version

This folder contains a **consolidated, standalone, single-file Java version** of the **Smart Food Redistribution Network** project, specifically organized for your **Java Lab Presentation, Code Walkthrough, and Viva Voce**.

---

## 1. Overview & Comparison

| Feature | Original Backend (`backend-java/`) | Presentation Version (`presentation-version/`) |
|---|---|---|
| **Structure** | Modular multi-package architecture (`models/`, `datastructures/`, `services/`, `server/`, etc.) | **Single self-contained `.java` source file** (`SmartFoodRedistribution.java`) |
| **Execution** | Embedded HTTP server on port 8080 connected to the offline Web UI | **Interactive Java Console Demonstration** running live data structures and algorithms |
| **Dependencies** | Requires `gson.jar` for REST API serialization | **Zero external dependencies** (compiles directly with standard JDK `javac`) |
| **Purpose** | Production-ready full-stack backend serving the web application | **Lab viva walkthrough**, demonstrating all 15 Java OOP concepts to your teacher in one file |

> **Note**: Your original C++ backend (`main.cpp`), multi-package Java backend (`backend-java/`), and frontend (`web/`) remain **100% untouched and safe**.

---

## 2. Compilation and Execution

### Requirements
- **JDK 17 or higher** (OpenJDK / Temurin / Oracle JDK)

### Compilation Command
Open your terminal inside this folder and run:
```bash
javac SmartFoodRedistribution.java
```

### Execution Command
```bash
java SmartFoodRedistribution
```

---

## 3. Section Guide & Line Reference for Presentation

When presenting this file to your teacher or evaluator in **VS Code**, use the table of contents below:

| Section | Heading in Code | Key Concepts to Highlight to Teacher |
|---|---|---|
| **Section 1** | `// 1. ENUMS` | `DonationStatus`, `DeliveryStatus`, `NeedPriority`, `FeasibilityStatus`. Type safety and status mapping. |
| **Section 2** | `// 2. INTERFACES` | `Matchable`, `Trackable`, `Notifiable`. Declares behavior without implementation. |
| **Section 3** | `// 3. ABSTRACT BASE CLASS: User` | `abstract class User`. Encapsulation via private fields (`id`, `name`, `phone`, `locationId`) and abstract contract `getUserType()`. |
| **Section 4** | `// 4. USER INHERITANCE HIERARCHY` | `Donor extends User`, `Volunteer extends User implements Trackable`, `Receiver extends User implements Matchable`, and concrete subclasses `NGO`, `CommunityKitchen`, `StreetSpot`. Runtime polymorphism via overridden `canAccept(...)` and `getReceiverType()`. |
| **Section 5** | `// 5. DOMAIN MODELS & TRACE STRUCTS` | `FoodDonation`, `Delivery`, `Location`, trace and result data objects. Composition and aggregation. |
| **Section 6** | `// 6. CUSTOM EXCEPTIONS` | `ValidationException`, `RecordNotFoundException`, `AllocationException`, `InvalidLocationException`, `InvalidDonationException`. |
| **Section 7** | `// 7. CUSTOM HASH TABLE: RecordStore<T>` | Handcrafted separate-chaining hash table with generic `Node<T>`, polynomial rolling hash ($h \times 31 + c$), dynamic rehashing at load factor $> 0.75$, and bucket inspection. |
| **Section 8** | `// 8. CUSTOM BINARY MIN-HEAPS` | Array-backed min-heaps: `DonationExpiryMinHeap` (earliest expiry with insertion-order tie-breaker) and `EventMinHeap` (discrete-event timeline). |
| **Section 9** | `// 9. CUSTOM FIFO QUEUE` | Singly linked list FIFO queue with explicit `head` and `tail` pointers for unmatched food waiting passes. |
| **Section 10** | `// 10. GRAPH & DIJKSTRA ALGORITHM` | `LocationGraph` with adjacency list, 10 locations, 12 road distances, and Dijkstra shortest path with parent-pointer backtracking. |
| **Section 11** | `// 11. CENTRAL NETWORK STATE` | `NetworkState` aggregating all 5 RecordStores, heaps, and simulation clock. |
| **Section 12** | `// 12. VOLUNTEER FEASIBILITY SERVICE` | 3-leg feasibility assessment distinguishing Case A (expires before pickup), Case B (expires during delivery), and Case C (feasible). |
| **Section 13** | `// 13. GREEDY ALLOCATION SERVICE` | Multi-criteria scoring formula: $(0.40 \times \text{Priority}) + (0.35 \times \text{QuantityFit}) + (0.25 \times \text{Closeness})$. Method overloading for `allocate()`. |
| **Section 14** | `// 14. DISCRETE-EVENT SIMULATION SERVICE` | Simulation clock advancing through event timestamps without CPU busy-waiting. |
| **Section 15** | `// 15. NOTIFICATION SERVICE` | Implements `Notifiable` interface for decoupled event and alert dispatching. |
| **Section 16** | `// 16. SUPPORTING UTILITIES` | `Clock` (simulation timeline starting Day 1, 14:00) and `IDGenerator` (thread-safe prefix counter). |
| **Section 17** | `// 17. MAIN PRESENTATION DEMONSTRATION` | Live executable demonstration showcasing entity initialization, hash table bucket inspection, Dijkstra routing, greedy allocation trace, event execution, and expiry waste tracking. |

---

## 4. How to Answer Viva Questions Using This File

### Q1. "Show me where Inheritance and Polymorphism are demonstrated."
**What to open**: Section 3 and Section 4.
**What to explain**:
- `User` is an `abstract class` holding common attributes (`id`, `name`, `phone`, `locationId`).
- `Donor`, `Volunteer`, and `Receiver` inherit from `User`.
- `Receiver` is extended by `NGO`, `CommunityKitchen`, and `StreetSpot`.
- **Runtime Polymorphism**: Call `receiver.canAccept(food, quantity, readyToEat)`. If the object is an `NGO`, it accepts any food with remaining need; if it is a `StreetSpot`, it strictly enforces `readyToEat == true` because street shelters lack cooking facilities.

### Q2. "Where are Interfaces used, and why not just use Abstract Classes?"
**What to open**: Section 2, Section 4, Section 5, Section 15.
**What to explain**:
- Java allows single class inheritance, so interfaces provide behavioral contracts across unrelated classes:
  - `Matchable`: Implemented by `Receiver` for food compatibility checks.
  - `Trackable`: Implemented by `Volunteer`, `FoodDonation`, and `Delivery` for real-time status tracking.
  - `Notifiable`: Implemented by `NotificationService` to decouple simulation event producers from logging sinks.

### Q3. "Show me your custom Hash Table implementation. How do you handle collisions and resizing?"
**What to open**: Section 7 (`RecordStore<T>`).
**What to explain**:
- **Separate Chaining**: Backed by a generic array of `Node<T>` buckets. Colliding keys are chained into singly-linked lists.
- **Rolling Hash**: Computes $h = h \times 31 + \text{char} \pmod{\text{bucketCount}}$.
- **Rehashing**: When load factor $\lambda = \frac{\text{count} + 1}{\text{buckets.length}} > 0.75$, the bucket count doubles and **existing nodes are relinked** into the new array without allocating new node objects.

### Q4. "How does the Greedy Allocation Algorithm select the best receiver?"
**What to open**: Section 13 (`AllocationService.calculateReceiverScoreBreakdown`).
**What to explain**:
- $\text{Score} = (0.40 \times \text{Priority}) + (0.35 \times \text{QuantityFit}) + (0.25 \times \text{Closeness})$.
- Evaluates eligible receivers, checks volunteer feasibility via Dijkstra travel times, and chooses the highest scoring receiver each round. Leftover food is queued in `FIFOQueue`.
