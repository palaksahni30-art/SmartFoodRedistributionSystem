# Smart Food Redistribution Network — Viva Notes

This document maps the features of `SmartFoodRedistribution` to the actual data structures, classes, functions, and time complexities implemented in `main.cpp`.

---

## 1. Feature-to-Data-Structure & Function Map

| Feature / Subsystem | Data Structure / Class | Key Functions in `main.cpp` | Time Complexity |
|---|---|---|---|
| **Entity Storage (Donors, Receivers, Volunteers, Donations, Deliveries)** | `RecordStore<T>` custom separate-chaining hash table (`vector<Node*>` with singly linked `Node { key, value, next }`) for `donorStore`, `receiverStore`, `volunteerStore`, `donationStore`, `deliveryStore` | `insert()`, `find()`, `update()`, `remove()`, `contains()`, `size()`, `clear()`, `getAll()`, `bucketInfo()`, `hashKey()`, `rehash()` | **O(1)** average (`insert`, `find`, `update`, `remove`, `contains`); **O(n)** worst-case (all keys in one bucket) & `getAll()` (**O(n log n)** due to sorting) |
| **Receiver Polymorphism & Eligibility** | Abstract `Receiver` with subclasses `NGO`, `CommunityKitchen`, `StreetSpot` | `getReceiverType()`, `canAccept(food, quantity, readyToEat)` | **O(1)** per receiver check |
| **Food Expiry Prioritization** | `DonationExpiryMinHeap` (array-backed binary min-heap on `expiryTime`, tie-broken by `insertionOrder`) | `push()`, `pop()`, `peek()`, `isEmpty()`, `toVector()`, `allocateMostUrgentDonation()` | **O(log n)** `push`/`pop`; **O(1)** `peek` |
| **Discrete-Event Simulation Timeline** | `EventMinHeap` (array-backed binary min-heap on `eventTime`, tie-broken by `insertionOrder`) | `push()`, `pop()`, `peek()`, `isEmpty()`, `toVector()`, `processEventsUntil()`, `advanceToNextEvent()` | **O(log n)** `push`/`pop`; **O(1)** `peek` |
| **City Road Network & Shortest Routes** | `LocationGraph` (weighted undirected adjacency list `unordered_map<string, vector<pair<string, double>>>`) | `addLocation()`, `addRoad()`, `shortestDistance()`, `shortestPath()`, `getAdjacencyList()` | **O((V + E) log V)** for Dijkstra's algorithm (`priority_queue`) |
| **Greedy Multi-Criteria Receiver Matching** | Greedy scoring over eligible receivers & feasible volunteers | `allocateDonationById()`, `calculateReceiverScoreBreakdown()`, `findFeasibleVolunteerTrace()`, `selectBestReceiver()`, `allocateDonation()` | **O(R * (V_loc + E) log V_loc + R * W)** per round (where `R` = receivers, `W` = volunteers) |
| **Simulation Clock & IDs** | `Clock` (`now` in minutes from Day 1, 14:00) & `IDGenerator` | `Clock::getNow()`, `Clock::advanceBy()`, `Clock::formatTime()`, `IDGenerator::nextID()` | **O(1)** |
| **Waiting Queue & Auto-Match** | `FIFOQueue<string> waitingQueue` (custom singly linked list with `head` & `tail` pointers) + `FoodDonation::inWaitingQueue` | `enqueue()`, `dequeue()`, `front()`, `empty()`, `size()`, `toVector()`, `runWaitingQueuePass()` | **O(1)** for `enqueue`, `dequeue`, `front`, `empty`, `size`; **O(Q)** per pass (where `Q` = queue size) |
| **Event Log** | `std::vector<string> eventLog` | `logEvent()`, `clear()`, `GET /api/log` | **O(1)** amortized append |
| **Thread-Safe HTTP API & Offline Web UI** | `httplib::Server` + `nlohmann::json` + `std::mutex g_appMutex` | `startServer()` serving `web/` and `/api/*` routes | Request-scoped mutex lock; **O(1)** to **O(n log n)** per endpoint |

---

## 2. Ten Plain-Language Viva Q&As

### Q1. Why did you use a min-heap (`DonationExpiryMinHeap`) for food donations instead of scanning a list every time?
Food donations expire at different times, and we always need the one expiring soonest. Scanning an unsorted list takes **O(n)** every time, whereas a min-heap keeps the earliest-expiring donation at index `0` (`peek()` in **O(1)**) and supports inserting or removing donations in **O(log n)** time.

### Q2. How does the `EventMinHeap` drive the simulation without wasting CPU time?
Instead of ticking minute-by-minute, the simulation uses **discrete-event simulation**. Pickups (`PICKUP_EVENT`) and deliveries (`DELIVERY_EVENT`) are pushed into `EventMinHeap`, while donation expiries live in `DonationExpiryMinHeap`. `processEventsUntil()` and `advanceToNextEvent()` jump the `Clock` directly to the earliest timestamp between the tops of those two heaps.

### Q3. Why do both min-heaps store an `insertionOrder` field?
If two donations expire at the exact same minute, or two simulation events happen at the exact same minute, comparing only timestamps would leave the order ambiguous. `insertionOrder` acts as a deterministic FIFO tie-breaker so the earlier-inserted item always comes out first.

### Q4. Why does `allocateMostUrgentDonation()` search a *copy* of `donationExpiryHeap` instead of popping from the real heap?
Popping from the real `donationExpiryHeap` would permanently remove donations that still need to be tracked for expiry later. By copying the heap and popping from the copy, we can skip already-expired, `FULLY_ALLOCATED`, or below-`MIN_FOOD_QTY` entries to find the next urgent eligible donation without corrupting future expiry tracking.

### Q5. How does `RecordStore<T>` store records, hash keys, and handle collisions?
`RecordStore<T>` is a custom **separate-chaining hash table** backed by a `vector<Node*>` of buckets (starting at `16` buckets), where each `Node` holds `{ string key; T value; Node *next; }`. `hashKey()` computes a polynomial rolling hash (`h = h * 31ULL + c` in `unsigned long long`) and takes `h % bucketCount`. When multiple keys map to the same bucket (a collision), they are linked into that bucket's singly linked list. Lookups and updates take **O(1)** on average, and **O(n)** in the worst case if all keys collide into a single bucket.

### Q6. When and how does `RecordStore<T>` resize, and why does `rehash()` relink nodes instead of copying?
Before inserting a new key, if `(size + 1) / bucketCount > 0.75` (`maxLoadFactor`), `RecordStore<T>` doubles `bucketCount` and calls `rehash()`. Instead of allocating new nodes or copying `T` values, `rehash()` recomputes `hashKey(curr->key, newBucketCount)` for each existing `Node*` and **relinks** it into the new bucket array. Because `Node` stays at the same heap address, any `T*` pointers previously returned by `find()` remain valid after rehashing.

### Q7. How does `LocationGraph` model the city, and how are travel times calculated?
`LocationGraph` stores an undirected weighted graph of locations (`L001`–`L010`) and road distances in kilometers using an adjacency list. `shortestDistance()` and `shortestPath()` run **Dijkstra's algorithm** (`O((V + E) log V)`) to find the shortest km route, and `calculateTravelTime()` converts distance to minutes using `VOLUNTEER_SPEED` (`20.0 km/h`, rounded up with `ceil`).

### Q8. How does the greedy matching algorithm choose which receiver gets a donation?
In each round, `allocateDonationById()` filters receivers using `canAccept()` (matching normalized `foodType`, positive `remainingNeedQty`, and `readyToEat` for `StreetSpot`), checks graph reachability, and finds the earliest-finishing feasible volunteer (`findFeasibleVolunteerTrace()`). Each candidate is scored by `calculateReceiverScoreBreakdown()`:
- **40% Priority** (`NORMAL = 1`, `HIGH = 2`, `EMERGENCY = 3` normalized to `0.0–1.0`)
- **35% Quantity Fit** (`min(remainingNeedQty, donationQty) / donationQty`)
- **25% Closeness** (`1.0 - distanceKm / maxDistanceKm`)
The receiver with the highest score wins that round.

### Q9. Why are `NGO`, `CommunityKitchen`, and `StreetSpot` subclasses of `Receiver`?
Using inheritance and polymorphism lets all receivers live together in one `RecordStore<shared_ptr<Receiver>>` while enforcing different acceptance rules via virtual `canAccept()`. Specifically, `NGO` and `CommunityKitchen` accept any matching food with remaining need, whereas `StreetSpot` additionally requires `readyToEat == true` because street spots have no cooking facilities.

### Q10. How does the web server stay thread-safe and completely offline?
The C++ backend uses single-header `httplib.h` and `json.hpp` compiled statically into `main.exe`, and serves plain HTML/CSS/vanilla JS/SVG files from `web/` with zero external CDNs. Every HTTP handler acquires `std::lock_guard<std::mutex> lock(g_appMutex)` before reading or modifying `RecordStore`, heaps, `waitingQueue`, `LocationGraph`, `Clock`, or `eventLog`, preventing race conditions (and internal helpers like `runWaitingQueuePass()` and `allocateDonationById()` do not re-lock the non-recursive mutex).

### Q11. Where is the FIFO queue (`FIFOQueue<string>`) used, why FIFO, and what is its complexity?
When `allocateDonationById()` finishes with unmatched leftover food (`remainingQty >= MIN_FOOD_QTY`) and no feasible receiver or volunteer, that donation ID is added to `waitingQueue` (using `FoodDonation::inWaitingQueue` so it is never enqueued twice). A **FIFO** singly linked list with `head` and `tail` pointers ensures fairness—donations that have been waiting longest are retried first on manual retry (`POST /api/retry-waiting`) or automatic re-matching (`autoMatchEnabled`). `enqueue()`, `dequeue()`, and `front()` all run in **O(1)** time. Leftover food that no receiver currently needs intentionally stays in the waiting queue until it expires (dropped on the next pass) or a new receiver/volunteer/delivery makes a match possible.
