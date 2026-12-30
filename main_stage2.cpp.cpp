#define NOMINMAX
#include <iostream>
#include <string>
#include <unordered_map>
#include <unordered_set>
#include <memory>
#include <sstream>
#include <iomanip>
#include <cassert>
#include <vector>
#include <queue>
#include <functional>
#include <limits>
#include <cmath>
#include <algorithm>
#include <mutex>

// Single-header libraries for HTTP server and JSON handling
#include "httplib.h"
#include "json.hpp"

using namespace std;
using json = nlohmann::json;

// Global mutex to synchronize HTTP request handlers
std::mutex g_appMutex;

const double MIN_FOOD_QTY = 2.0;
const double VOLUNTEER_SPEED = 20.0; // km per hour

// =============================================
// 1. ENUMS
// =============================================

enum class DonationStatus
{
    AVAILABLE,
    WAITING,
    PARTIALLY_ALLOCATED,
    FULLY_ALLOCATED,
    EXPIRED
};

// CANCELLED status removed per project specification
enum class DeliveryStatus
{
    ASSIGNED,
    PICKED_UP,
    DELIVERED
};

enum class NeedPriority
{
    NORMAL = 1,
    HIGH = 2,
    EMERGENCY = 3
};

// =============================================
// 2. DONOR CLASS
// =============================================

struct Donor
{
    string donorID;
    string name;
    string phone;
    string locationId;
};

// =============================================
// 3. ABSTRACT RECEIVER CLASS
// =============================================

class Receiver
{
public:
    string receiverID;
    string name;
    string phone;
    string locationId;

    string foodType;

    double requiredQty;
    double remainingNeedQty;

    NeedPriority needPriority;

    Receiver(string id, string n, string p,
             string loc, string food,
             double qty, NeedPriority priority)
    {
        receiverID = id;
        name = n;
        phone = p;
        locationId = loc;
        foodType = food;

        requiredQty = qty;
        remainingNeedQty = qty;

        needPriority = priority;
    }

    virtual string getReceiverType() const = 0;

    virtual bool canAccept(
        const string &food,
        double quantity,
        bool readyToEat) const = 0;

    virtual ~Receiver() {}
};

// =============================================
// 3A. NGO CLASS
// =============================================

class NGO : public Receiver
{
public:
    NGO(string id, string n, string p,
        string loc, string food,
        double qty, NeedPriority priority)
        : Receiver(id, n, p, loc, food, qty, priority)
    {
    }

    string getReceiverType() const override
    {
        return "NGO";
    }

    bool canAccept(
        const string &food,
        double quantity,
        bool readyToEat) const override
    {
        return food == foodType &&
               quantity > 0 &&
               remainingNeedQty > 0;
    }
};

// =============================================
// 3B. COMMUNITY KITCHEN CLASS
// =============================================

class CommunityKitchen : public Receiver
{
public:
    CommunityKitchen(string id, string n, string p,
                     string loc, string food,
                     double qty, NeedPriority priority)
        : Receiver(id, n, p, loc, food, qty, priority)
    {
    }

    string getReceiverType() const override
    {
        return "Community Kitchen";
    }

    bool canAccept(
        const string &food,
        double quantity,
        bool readyToEat) const override
    {
        return food == foodType &&
               quantity > 0 &&
               remainingNeedQty > 0;
    }
};

// =============================================
// 3C. STREET SPOT CLASS
// =============================================

class StreetSpot : public Receiver
{
public:
    StreetSpot(string id, string n, string p,
               string loc, string food,
               double qty, NeedPriority priority)
        : Receiver(id, n, p, loc, food, qty, priority)
    {
    }

    string getReceiverType() const override
    {
        return "Street Spot";
    }

    bool canAccept(
        const string &food,
        double quantity,
        bool readyToEat) const override
    {
        return food == foodType &&
               quantity > 0 &&
               remainingNeedQty > 0 &&
               readyToEat;
    }
};

// =============================================
// 4. VOLUNTEER CLASS
// =============================================

struct Volunteer
{
    string volunteerID;
    string name;
    string phone;

    string currentLocation;

    int freeAt;
};

// =============================================
// 5. FOOD DONATION CLASS
// =============================================

struct FoodDonation
{
    string donationID;
    string donorID;

    string foodType;

    double totalQty;
    double remainingQty;

    int expiryTime;

    bool readyToEat;

    DonationStatus status;
};

// Stores the priority information for each donation
struct DonationHeapNode
{
    int expiryTime;
    string donationID;
    int insertionOrder;
};

enum EventType
{
    PICKUP_EVENT,
    DELIVERY_EVENT
};

struct SimulationEvent
{
    int eventTime;
    string deliveryID;
    EventType eventType;
    int insertionOrder;
};

// Custom Min-Heap for donation expiry
class DonationExpiryMinHeap
{
private:
    vector<DonationHeapNode> heap;
    int orderCounter = 0;

    // Checks which donation has higher priority
    bool hasHigherPriority(const DonationHeapNode &a,
                           const DonationHeapNode &b)
    {
        if (a.expiryTime != b.expiryTime)
            return a.expiryTime < b.expiryTime;

        return a.insertionOrder < b.insertionOrder;
    }

    // Maintains Min-Heap property upwards
    void heapifyUp(int index)
    {
        while (index > 0)
        {
            int parent = (index - 1) / 2;

            if (hasHigherPriority(heap[index], heap[parent]))
            {
                swap(heap[index], heap[parent]);
                index = parent;
            }
            else
            {
                break;
            }
        }
    }

    // Maintains Min-Heap property downwards
    void heapifyDown(int index)
    {
        int n = heap.size();

        while (true)
        {
            int smallest = index;
            int left = 2 * index + 1;
            int right = 2 * index + 2;

            if (left < n &&
                hasHigherPriority(heap[left], heap[smallest]))
            {
                smallest = left;
            }

            if (right < n &&
                hasHigherPriority(heap[right], heap[smallest]))
            {
                smallest = right;
            }

            if (smallest != index)
            {
                swap(heap[index], heap[smallest]);
                index = smallest;
            }
            else
            {
                break;
            }
        }
    }

public:
    void clear()
    {
        heap.clear();
        orderCounter = 0;
    }

    // Insert a donation into the Min-Heap
    void push(int expiry, string id)
    {
        DonationHeapNode node;
        node.expiryTime = expiry;
        node.donationID = id;
        node.insertionOrder = orderCounter++;

        heap.push_back(node);
        heapifyUp(heap.size() - 1);
    }

    // View the highest-priority donation
    bool peek(DonationHeapNode &result) const
    {
        if (heap.empty())
            return false;

        result = heap[0];
        return true;
    }

    // Remove the highest-priority donation
    void pop()
    {
        if (heap.empty())
            return;

        heap[0] = heap.back();
        heap.pop_back();

        if (!heap.empty())
            heapifyDown(0);
    }

    bool empty() const
    {
        return heap.empty();
    }

    int size() const
    {
        return heap.size();
    }
};

class EventMinHeap
{
private:
    vector<SimulationEvent> heap;
    int nextOrder = 0;

    bool hasHigherPriority(
        const SimulationEvent &a,
        const SimulationEvent &b)
    {
        if (a.eventTime != b.eventTime)
        {
            return a.eventTime < b.eventTime;
        }

        return a.insertionOrder < b.insertionOrder;
    }

    void heapifyUp(int index)
    {
        while (index > 0)
        {
            int parent = (index - 1) / 2;

            if (hasHigherPriority(heap[index], heap[parent]))
            {
                swap(heap[index], heap[parent]);
                index = parent;
            }
            else
            {
                break;
            }
        }
    }

    void heapifyDown(int index)
    {
        int size = static_cast<int>(heap.size());

        while (true)
        {
            int smallest = index;
            int left = 2 * index + 1;
            int right = 2 * index + 2;

            if (left < size &&
                hasHigherPriority(heap[left], heap[smallest]))
            {
                smallest = left;
            }

            if (right < size &&
                hasHigherPriority(heap[right], heap[smallest]))
            {
                smallest = right;
            }

            if (smallest == index)
            {
                break;
            }

            swap(heap[index], heap[smallest]);
            index = smallest;
        }
    }

public:
    void push(SimulationEvent event)
    {
        event.insertionOrder = nextOrder++;
        heap.push_back(event);
        heapifyUp(static_cast<int>(heap.size()) - 1);
    }

    bool empty() const
    {
        return heap.empty();
    }

    int size() const
    {
        return static_cast<int>(heap.size());
    }

    SimulationEvent peek() const
    {
        return heap.front();
    }

    SimulationEvent pop()
    {
        SimulationEvent result = heap.front();

        heap[0] = heap.back();
        heap.pop_back();

        if (!heap.empty())
        {
            heapifyDown(0);
        }

        return result;
    }

    void clear()
    {
        heap.clear();
        nextOrder = 0;
    }
};

// Graph representing locations and road distances
class LocationGraph
{
private:
    unordered_map<string, vector<pair<string, double>>> adjList;

public:
    void clear()
    {
        adjList.clear();
    }

    // Add a road between two locations (bidirectional)
    void addEdge(string from, string to, double distance)
    {
        adjList[from].push_back({to, distance});
        adjList[to].push_back({from, distance});
    }

    // Find shortest distance using Dijkstra's algorithm
    double shortestDistance(string source, string destination)
    {
        if (adjList.find(source) == adjList.end() ||
            adjList.find(destination) == adjList.end())
        {
            return -1;
        }

        unordered_map<string, double> dist;

        for (const auto &location : adjList)
        {
            dist[location.first] = numeric_limits<double>::infinity();
        }

        // Min-priority queue: {distance, location}
        priority_queue<
            pair<double, string>,
            vector<pair<double, string>>,
            greater<pair<double, string>>>
            pq;

        dist[source] = 0;
        pq.push({0, source});

        while (!pq.empty())
        {
            double currentDistance = pq.top().first;
            string currentLocation = pq.top().second;

            pq.pop();

            if (currentDistance > dist[currentLocation])
            {
                continue;
            }

            if (currentLocation == destination)
            {
                return currentDistance;
            }

            for (const auto &neighbour : adjList[currentLocation])
            {
                string nextLocation = neighbour.first;
                double roadDistance = neighbour.second;

                double newDistance = currentDistance + roadDistance;

                if (newDistance < dist[nextLocation])
                {
                    dist[nextLocation] = newDistance;
                    pq.push({newDistance, nextLocation});
                }
            }
        }

        return -1;
    }
};

// =============================================
// 6. DELIVERY CLASS
// =============================================

struct Delivery
{
    string deliveryID;

    string donationID;
    string receiverID;
    string volunteerID;

    double qty;

    DeliveryStatus status;

    int pickupTime;
    int completionTime;
};

// =============================================
// 7. CLOCK CLASS
// =============================================

class Clock
{
private:
    int now;
    int startHour;
    int startMinute;

public:
    Clock()
    {
        now = 0;
        // Simulation begins at Day 1, 14:00
        startHour = 14;
        startMinute = 0;
    }

    int getNow() const
    {
        return now;
    }

    bool advanceBy(int minutes)
    {
        if (minutes <= 0)
        {
            return false;
        }

        now += minutes;
        return true;
    }

    // Format any time in simulation minutes into "Day X, HH:MM"
    static string formatTime(int minutes)
    {
        int totalMinutes = 14 * 60 + 0 + minutes;

        int day = totalMinutes / 1440 + 1;
        int hour = (totalMinutes / 60) % 24;
        int minute = totalMinutes % 60;

        stringstream ss;
        ss << "Day " << day << ", "
           << setfill('0') << setw(2) << hour
           << ":"
           << setfill('0') << setw(2) << minute;

        return ss.str();
    }

    string getFormattedTime() const
    {
        return formatTime(now);
    }
};

// =============================================
// 8. AUTOMATIC ID GENERATOR
// =============================================

class IDGenerator
{
private:
    unordered_map<string, int> counters;

public:
    string generateID(const string &prefix)
    {
        counters[prefix]++;

        stringstream ss;
        ss << prefix
           << setfill('0') << setw(3)
           << counters[prefix];

        return ss.str();
    }
};

// =============================================
// 9. GENERIC RECORD STORE
// =============================================

template <typename T>
class RecordStore
{
private:
    unordered_map<string, T> records;

public:
    void clear()
    {
        records.clear();
    }

    // INSERT
    bool insert(const string &id, const T &record)
    {
        if (records.find(id) != records.end())
        {
            return false;
        }

        records[id] = record;
        return true;
    }

    // FIND
    T *find(const string &id)
    {
        auto it = records.find(id);
        if (it == records.end())
        {
            return nullptr;
        }

        return &(it->second);
    }

    // UPDATE
    bool update(const string &id, const T &record)
    {
        auto it = records.find(id);
        if (it == records.end())
        {
            return false;
        }

        it->second = record;
        return true;
    }

    // DELETE
    bool remove(const string &id)
    {
        return records.erase(id) > 0;
    }

    // CHECK EXISTENCE
    bool contains(const string &id) const
    {
        return records.find(id) != records.end();
    }

    // NUMBER OF RECORDS
    int size() const
    {
        return static_cast<int>(records.size());
    }

    // Returns records sorted deterministically by ID (map key)
    vector<T> getAll() const
    {
        vector<pair<string, T>> sortedItems(records.begin(), records.end());
        sort(sortedItems.begin(), sortedItems.end(),
             [](const pair<string, T> &a, const pair<string, T> &b) {
                 return a.first < b.first;
             });

        vector<T> result;
        result.reserve(sortedItems.size());
        for (const auto &item : sortedItems)
        {
            result.push_back(item.second);
        }

        return result;
    }
};

// =============================================
// 10. GLOBAL RECORD STORES & SIMULATION STATE
// =============================================

RecordStore<Donor> donorStore;
RecordStore<shared_ptr<Receiver>> receiverStore;
RecordStore<Volunteer> volunteerStore;
RecordStore<FoodDonation> donationStore;
DonationExpiryMinHeap donationExpiryHeap;
EventMinHeap eventHeap;
RecordStore<Delivery> deliveryStore;
vector<string> eventLog;

IDGenerator idGenerator;
Clock simulationClock;
LocationGraph locationGraph;

// Counters for food distribution metrics (in kg)
double totalKgDelivered = 0.0;
double totalKgWasted = 0.0;

void logEvent(string message)
{
    string entry = simulationClock.getFormattedTime() + " | " + message;
    eventLog.push_back(entry);
}

// =============================================
// 11. GRAPH SETUP
// =============================================

void seedGraph()
{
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

// =============================================
// 12. TRAVEL TIME & MATCHING ALGORITHMS
// =============================================

int calculateTravelTime(double distanceKm)
{
    if (distanceKm < 0)
    {
        return -1;
    }

    double timeHours = distanceKm / VOLUNTEER_SPEED;
    double timeMinutes = timeHours * 60;
    return static_cast<int>(ceil(timeMinutes));
}

double calculateReceiverScore(
    const Receiver &receiver,
    double donationQty,
    double distanceKm,
    double maxDistanceKm)
{
    // Factor 1: Need Priority (0 to 1)
    double priorityScore =
        (static_cast<int>(receiver.needPriority) - 1) / 2.0;

    // Factor 2: Quantity Fit (0 to 1)
    double quantityFit =
        min(receiver.remainingNeedQty, donationQty) / donationQty;

    // Factor 3: Closeness (0 to 1)
    double closenessScore = 0;

    if (maxDistanceKm > 0)
    {
        closenessScore = 1.0 - (distanceKm / maxDistanceKm);
        closenessScore = max(0.0, closenessScore);
    }
    else if (distanceKm == 0)
    {
        closenessScore = 1.0;
    }

    // Weighted Greedy Score
    double finalScore =
        (0.40 * priorityScore) +
        (0.35 * quantityFit) +
        (0.25 * closenessScore);

    return finalScore;
}

string findFeasibleVolunteer(
    const FoodDonation &donation,
    const Receiver &receiver,
    int &totalTravelMinutes)
{
    Donor *donor = donorStore.find(donation.donorID);
    if (donor == nullptr)
    {
        return "";
    }

    int currentTime = simulationClock.getNow();
    vector<Volunteer> volunteers = volunteerStore.getAll();

    string bestVolunteerID = "";
    int minimumTravelTime = numeric_limits<int>::max();

    // Calculate donor-to-receiver distance
    double deliveryDistance = locationGraph.shortestDistance(
        donor->locationId,
        receiver.locationId);

    if (deliveryDistance < 0)
    {
        return "";
    }

    int deliveryTime = calculateTravelTime(deliveryDistance);

    for (const auto &volunteer : volunteers)
    {
        // Skip volunteers who are currently busy
        if (volunteer.freeAt > currentTime)
        {
            continue;
        }

        // Calculate volunteer-to-donor distance
        double pickupDistance = locationGraph.shortestDistance(
            volunteer.currentLocation,
            donor->locationId);

        if (pickupDistance < 0)
        {
            continue;
        }

        int pickupTime = calculateTravelTime(pickupDistance);
        int totalTime = pickupTime + deliveryTime;

        // Check whether delivery finishes before expiry
        if (currentTime + totalTime > donation.expiryTime)
        {
            continue;
        }

        // Select volunteer with minimum travel time
        if (totalTime < minimumTravelTime)
        {
            minimumTravelTime = totalTime;
            bestVolunteerID = volunteer.volunteerID;
        }
    }

    if (bestVolunteerID != "")
    {
        totalTravelMinutes = minimumTravelTime;
    }

    return bestVolunteerID;
}

shared_ptr<Receiver> selectBestReceiver(const FoodDonation &donation)
{
    cout << "\n--- GREEDY RECEIVER SELECTION ---\n";

    // Find the donor who registered this donation
    Donor *donor = donorStore.find(donation.donorID);
    if (donor == nullptr)
    {
        cout << "Donor record not found!\n";
        return nullptr;
    }

    struct Candidate
    {
        shared_ptr<Receiver> receiver;
        double distance;
        string volunteerID;
        int totalTravelMinutes;
    };

    vector<Candidate> candidates;
    double maxDistance = 0;

    // Examine all registered receivers
    vector<shared_ptr<Receiver>> receivers = receiverStore.getAll();

    for (const auto &receiver : receivers)
    {
        double allocationQty =
            min(donation.remainingQty, receiver->remainingNeedQty);

        // Minimum delivery quantity must be 2 kg
        if (allocationQty < MIN_FOOD_QTY)
            continue;

        // Check food compatibility and receiver capacity
        if (!receiver->canAccept(
                donation.foodType,
                allocationQty,
                donation.readyToEat))
        {
            continue;
        }

        // Calculate shortest route from donor to receiver
        double distance = locationGraph.shortestDistance(
            donor->locationId,
            receiver->locationId);

        if (distance < 0)
            continue;

        // Check whether a volunteer can complete this delivery
        int totalTravelMinutes = 0;
        string volunteerID = findFeasibleVolunteer(
            donation,
            *receiver,
            totalTravelMinutes);

        if (volunteerID == "")
        {
            cout << "\nSkipping " << receiver->name
                 << " - no feasible volunteer available.\n";
            continue;
        }

        candidates.push_back({receiver,
                              distance,
                              volunteerID,
                              totalTravelMinutes});

        maxDistance = max(maxDistance, distance);
    }

    if (candidates.empty())
    {
        cout << "No eligible receiver with a feasible volunteer found!\n";
        return nullptr;
    }

    // Select the receiver with the highest score
    shared_ptr<Receiver> bestReceiver = nullptr;
    double highestScore = -1;

    for (const auto &candidate : candidates)
    {
        double score = calculateReceiverScore(
            *candidate.receiver,
            donation.remainingQty,
            candidate.distance,
            maxDistance);

        cout << "\nReceiver: " << candidate.receiver->name;
        cout << "\nDistance: " << candidate.distance << " km";
        cout << "\nFeasible Volunteer: " << candidate.volunteerID;
        cout << "\nTotal Travel Time: "
             << candidate.totalTravelMinutes << " minutes";
        cout << "\nScore: " << fixed << setprecision(3) << score << "\n";

        if (score > highestScore)
        {
            highestScore = score;
            bestReceiver = candidate.receiver;
        }
    }

    cout << "\n-----------------------------\n";
    cout << "BEST RECEIVER SELECTED!\n";
    cout << "Receiver ID: " << bestReceiver->receiverID << "\n";
    cout << "Receiver Name: " << bestReceiver->name << "\n";
    cout << "Receiver Type: " << bestReceiver->getReceiverType() << "\n";
    cout << "Final Score: " << highestScore << "\n";

    return bestReceiver;
}

// =============================================
// 13. CORE EVENT PROCESSING (NO CIN/COUT)
// =============================================

// Helper to convert DeliveryStatus to human-readable string
string getDeliveryStatusName(DeliveryStatus status)
{
    switch (status)
    {
    case DeliveryStatus::ASSIGNED:
        return "ASSIGNED";
    case DeliveryStatus::PICKED_UP:
        return "PICKED UP";
    case DeliveryStatus::DELIVERED:
        return "DELIVERED";
    }
    return "UNKNOWN";
}

// Advances the simulation clock up to targetTime and processes all intermediate events.
// Returns a list of event messages produced during this advance. Contains NO cin/cout.
vector<string> processEventsUntil(int targetTime)
{
    vector<string> producedEvents;

    while (true)
    {
        SimulationEvent nextEvent;
        DonationHeapNode nextExpiry;

        bool hasDeliveryEvent = !eventHeap.empty();
        bool hasExpiryEvent = donationExpiryHeap.peek(nextExpiry);

        bool deliveryReady =
            hasDeliveryEvent &&
            eventHeap.peek().eventTime <= targetTime;

        bool expiryReady =
            hasExpiryEvent &&
            nextExpiry.expiryTime <= targetTime;

        // No more events to process within this time period.
        if (!deliveryReady && !expiryReady)
        {
            break;
        }

        // Process whichever event occurs first.
        // Delivery events are processed first if times are equal.
        if (deliveryReady &&
            (!expiryReady ||
             eventHeap.peek().eventTime <= nextExpiry.expiryTime))
        {
            SimulationEvent event = eventHeap.pop();

            if (event.eventTime > simulationClock.getNow())
            {
                simulationClock.advanceBy(
                    event.eventTime - simulationClock.getNow());
            }

            Delivery *delivery = deliveryStore.find(event.deliveryID);
            if (delivery == nullptr)
            {
                continue;
            }

            if (event.eventType == PICKUP_EVENT)
            {
                if (delivery->status == DeliveryStatus::ASSIGNED)
                {
                    delivery->status = DeliveryStatus::PICKED_UP;
                    string logMsg = "Delivery " + delivery->deliveryID + " picked up.";
                    logEvent(logMsg);

                    string eventMsg = "[EVENT] Delivery " + delivery->deliveryID + " has been PICKED UP!";
                    producedEvents.push_back(eventMsg);
                }
            }
            else if (event.eventType == DELIVERY_EVENT)
            {
                if (delivery->status == DeliveryStatus::PICKED_UP)
                {
                    delivery->status = DeliveryStatus::DELIVERED;
                    totalKgDelivered += delivery->qty;

                    string logMsg = "Delivery " + delivery->deliveryID + " delivered.";
                    logEvent(logMsg);

                    Volunteer *volunteer = volunteerStore.find(delivery->volunteerID);
                    auto *receiverRecord = receiverStore.find(delivery->receiverID);

                    if (volunteer != nullptr && receiverRecord != nullptr)
                    {
                        volunteer->currentLocation = (*receiverRecord)->locationId;
                    }

                    string eventMsg = "[EVENT] Delivery " + delivery->deliveryID + " has been DELIVERED!";
                    producedEvents.push_back(eventMsg);
                }
            }
        }
        else
        {
            // Process donation expiry.
            donationExpiryHeap.pop();

            if (nextExpiry.expiryTime > simulationClock.getNow())
            {
                simulationClock.advanceBy(
                    nextExpiry.expiryTime - simulationClock.getNow());
            }

            FoodDonation *donation = donationStore.find(nextExpiry.donationID);

            if (donation != nullptr &&
                donation->remainingQty > 0 &&
                donation->status != DonationStatus::FULLY_ALLOCATED &&
                donation->status != DonationStatus::EXPIRED)
            {
                donation->status = DonationStatus::EXPIRED;
                totalKgWasted += donation->remainingQty;

                string logMsg = "Donation " + donation->donationID +
                                " expired. Wasted quantity: " +
                                to_string(donation->remainingQty) + " kg.";
                logEvent(logMsg);

                string eventMsg = "[EXPIRY EVENT] Donation " + donation->donationID +
                                  " has EXPIRED! (Wasted: " +
                                  to_string(donation->remainingQty) + " kg)";
                producedEvents.push_back(eventMsg);
            }
        }
    }

    // Move clock to the requested final time.
    int remainingMinutes = targetTime - simulationClock.getNow();
    if (remainingMinutes > 0)
    {
        simulationClock.advanceBy(remainingMinutes);
    }

    return producedEvents;
}

// Advances the simulation to the next real scheduled event time and returns the events.
vector<string> advanceToNextEvent()
{
    vector<string> allEvents;

    while (true)
    {
        int nextTime = -1;

        if (!eventHeap.empty())
        {
            nextTime = eventHeap.peek().eventTime;
        }

        DonationHeapNode nextExpiry;
        if (donationExpiryHeap.peek(nextExpiry))
        {
            if (nextTime == -1 || nextExpiry.expiryTime < nextTime)
            {
                nextTime = nextExpiry.expiryTime;
            }
        }

        // No upcoming events found in either heap
        if (nextTime == -1)
        {
            break;
        }

        int targetTime = max(nextTime, simulationClock.getNow());
        vector<string> evs = processEventsUntil(targetTime);
        for (const auto &e : evs)
        {
            allEvents.push_back(e);
        }

        // If at least one event fired, return
        if (!allEvents.empty())
        {
            break;
        }

        // Stop if both heaps are exhausted
        if (eventHeap.empty() && donationExpiryHeap.empty())
        {
            break;
        }
    }

    return allEvents;
}

// =============================================
// 14. DEMO DATA SEEDING
// =============================================

void seedDemoData()
{
    // Clear all existing records
    donorStore.clear();
    receiverStore.clear();
    volunteerStore.clear();
    donationStore.clear();
    deliveryStore.clear();

    eventLog.clear();
    eventHeap.clear();
    donationExpiryHeap.clear();

    // Reset counters and simulation state
    totalKgDelivered = 0.0;
    totalKgWasted = 0.0;
    idGenerator = IDGenerator{};
    simulationClock = Clock{};

    // Reset and rebuild location graph
    locationGraph.clear();
    seedGraph();

    // Add demo donors
    Donor d1{
        idGenerator.generateID("D"),
        "Demo Donor 1",
        "9876543210",
        "L001"};

    Donor d2{
        idGenerator.generateID("D"),
        "Demo Donor 2",
        "9876543211",
        "L003"};

    donorStore.insert(d1.donorID, d1);
    donorStore.insert(d2.donorID, d2);

    // Add demo receivers
    shared_ptr<Receiver> r1 =
        make_shared<NGO>(
            idGenerator.generateID("R"),
            "Helping Hands",
            "9876543212",
            "L002",
            "Rice",
            4.0,
            NeedPriority::HIGH);

    shared_ptr<Receiver> r2 =
        make_shared<NGO>(
            idGenerator.generateID("R"),
            "Food Care",
            "9876543213",
            "L003",
            "Rice",
            3.0,
            NeedPriority::NORMAL);

    receiverStore.insert(r1->receiverID, r1);
    receiverStore.insert(r2->receiverID, r2);

    // Add demo volunteers
    Volunteer v1{
        idGenerator.generateID("V"),
        "Demo Volunteer 1",
        "9876543214",
        "L001",
        90};

    Volunteer v2{
        idGenerator.generateID("V"),
        "Demo Volunteer 2",
        "9876543215",
        "L004",
        0};

    volunteerStore.insert(v1.volunteerID, v1);
    volunteerStore.insert(v2.volunteerID, v2);

    // Add demo donation
    FoodDonation f1;
    f1.donationID = idGenerator.generateID("F");
    f1.donorID = d1.donorID;
    f1.foodType = "Rice";
    f1.totalQty = 10.0;
    f1.remainingQty = 10.0;
    f1.expiryTime = simulationClock.getNow() + 300;
    f1.readyToEat = false;
    f1.status = DonationStatus::AVAILABLE;

    donationStore.insert(f1.donationID, f1);
    donationExpiryHeap.push(f1.expiryTime, f1.donationID);
}

// =============================================
// 15. JSON STATE BUILDER FOR REST API
// =============================================

json buildStateJson()
{
    json state;

    // 1. Clock details
    state["clock"] = {
        {"text", simulationClock.getFormattedTime()},
        {"minutes", simulationClock.getNow()}
    };

    // 2. Compute active deliveries (ASSIGNED or PICKED_UP)
    vector<Delivery> deliveries = deliveryStore.getAll();
    int activeDeliveries = 0;
    for (const auto &d : deliveries)
    {
        if (d.status == DeliveryStatus::ASSIGNED || d.status == DeliveryStatus::PICKED_UP)
        {
            activeDeliveries++;
        }
    }

    // 3. System statistics
    state["stats"] = {
        {"totalDonations", donationStore.size()},
        {"totalReceivers", receiverStore.size()},
        {"totalVolunteers", volunteerStore.size()},
        {"totalDeliveries", deliveryStore.size()},
        {"totalKgDelivered", totalKgDelivered},
        {"totalKgWasted", totalKgWasted},
        {"activeDeliveries", activeDeliveries}
    };

    // 3b. Donors list
    json donorsJson = json::array();
    vector<Donor> donors = donorStore.getAll();
    for (const auto &d : donors)
    {
        donorsJson.push_back({
            {"donorID", d.donorID},
            {"name", d.name},
            {"phone", d.phone},
            {"locationId", d.locationId}
        });
    }
    state["donors"] = donorsJson;

    // 4. Donations list with raw minutes & formatted expiry string
    json donationsJson = json::array();
    vector<FoodDonation> donations = donationStore.getAll();
    for (const auto &f : donations)
    {
        string statusStr = "UNKNOWN";
        switch (f.status)
        {
        case DonationStatus::AVAILABLE: statusStr = "AVAILABLE"; break;
        case DonationStatus::WAITING: statusStr = "WAITING"; break;
        case DonationStatus::PARTIALLY_ALLOCATED: statusStr = "PARTIALLY ALLOCATED"; break;
        case DonationStatus::FULLY_ALLOCATED: statusStr = "FULLY ALLOCATED"; break;
        case DonationStatus::EXPIRED: statusStr = "EXPIRED"; break;
        }

        donationsJson.push_back({
            {"donationID", f.donationID},
            {"donorID", f.donorID},
            {"foodType", f.foodType},
            {"totalQty", f.totalQty},
            {"remainingQty", f.remainingQty},
            {"expiryTime", f.expiryTime},
            {"expiryTimeFormatted", Clock::formatTime(f.expiryTime)},
            {"readyToEat", f.readyToEat},
            {"status", statusStr}
        });
    }
    state["donations"] = donationsJson;

    // 5. Receivers list
    json receiversJson = json::array();
    vector<shared_ptr<Receiver>> receivers = receiverStore.getAll();
    for (const auto &r : receivers)
    {
        string priorityText = "Normal";
        switch (r->needPriority)
        {
        case NeedPriority::NORMAL: priorityText = "Normal"; break;
        case NeedPriority::HIGH: priorityText = "High"; break;
        case NeedPriority::EMERGENCY: priorityText = "Emergency"; break;
        }

        receiversJson.push_back({
            {"receiverID", r->receiverID},
            {"name", r->name},
            {"phone", r->phone},
            {"locationId", r->locationId},
            {"foodType", r->foodType},
            {"requiredQty", r->requiredQty},
            {"remainingNeedQty", r->remainingNeedQty},
            {"needPriority", static_cast<int>(r->needPriority)},
            {"needPriorityText", priorityText},
            {"receiverType", r->getReceiverType()}
        });
    }
    state["receivers"] = receiversJson;

    // 6. Volunteers list
    json volunteersJson = json::array();
    vector<Volunteer> volunteers = volunteerStore.getAll();
    for (const auto &v : volunteers)
    {
        volunteersJson.push_back({
            {"volunteerID", v.volunteerID},
            {"name", v.name},
            {"phone", v.phone},
            {"currentLocation", v.currentLocation},
            {"freeAt", v.freeAt},
            {"freeAtFormatted", Clock::formatTime(v.freeAt)},
            {"isAvailable", v.freeAt <= simulationClock.getNow()}
        });
    }
    state["volunteers"] = volunteersJson;

    // 7. Deliveries list
    json deliveriesJson = json::array();
    for (const auto &d : deliveries)
    {
        deliveriesJson.push_back({
            {"deliveryID", d.deliveryID},
            {"donationID", d.donationID},
            {"receiverID", d.receiverID},
            {"volunteerID", d.volunteerID},
            {"qty", d.qty},
            {"status", getDeliveryStatusName(d.status)},
            {"pickupTime", d.pickupTime},
            {"pickupTimeFormatted", Clock::formatTime(d.pickupTime)},
            {"completionTime", d.completionTime},
            {"completionTimeFormatted", Clock::formatTime(d.completionTime)}
        });
    }
    state["deliveries"] = deliveriesJson;

    return state;
}

// =============================================
// 16. HTTP REST API SERVER SETUP
// =============================================

void startServer(int port = 8080)
{
    httplib::Server svr;

    // Serve static files from web/ directory
    svr.set_mount_point("/", "./web");

    // Add CORS headers so web clients can access the API
    svr.set_default_headers({
        {"Access-Control-Allow-Origin", "*"},
        {"Access-Control-Allow-Methods", "GET, POST, OPTIONS"},
        {"Access-Control-Allow-Headers", "Content-Type"}
    });

    // Handle pre-flight CORS OPTIONS requests
    svr.Options(".*", [](const httplib::Request &, httplib::Response &res) {
        res.status = 200;
    });

    // GET /api/state
    // Returns full simulation state (clock, stats, donations, receivers, volunteers, deliveries)
    svr.Get("/api/state", [](const httplib::Request &, httplib::Response &res) {
        std::lock_guard<std::mutex> lock(g_appMutex);
        json state = buildStateJson();
        res.set_content(state.dump(2), "application/json");
    });

    // POST /api/advance
    // Advances clock by requested minutes and executes intermediate events
    svr.Post("/api/advance", [](const httplib::Request &req, httplib::Response &res) {
        std::lock_guard<std::mutex> lock(g_appMutex);

        json body;
        try {
            body = json::parse(req.body);
        } catch (...) {
            res.status = 400;
            res.set_content(json{{"error", "Invalid JSON body."}}.dump(), "application/json");
            return;
        }

        if (!body.contains("minutes") || !body["minutes"].is_number_integer()) {
            res.status = 400;
            res.set_content(json{{"error", "Missing or invalid 'minutes' field. Integer required."}}.dump(), "application/json");
            return;
        }

        int minutes = body["minutes"].get<int>();
        if (minutes <= 0) {
            res.status = 400;
            res.set_content(json{{"error", "Minutes must be a positive integer."}}.dump(), "application/json");
            return;
        }

        int targetTime = simulationClock.getNow() + minutes;
        vector<string> events = processEventsUntil(targetTime);

        json response = {
            {"success", true},
            {"events", events},
            {"clock", {
                {"text", simulationClock.getFormattedTime()},
                {"minutes", simulationClock.getNow()}
            }}
        };
        res.set_content(response.dump(2), "application/json");
    });

    // POST /api/advance-next-event
    // Jumps simulation time directly to the next scheduled event
    svr.Post("/api/advance-next-event", [](const httplib::Request &, httplib::Response &res) {
        std::lock_guard<std::mutex> lock(g_appMutex);

        if (eventHeap.empty() && donationExpiryHeap.empty()) {
            res.status = 400;
            res.set_content(json{{"error", "No upcoming events scheduled in the simulation."}}.dump(), "application/json");
            return;
        }

        vector<string> events = advanceToNextEvent();

        json response = {
            {"success", true},
            {"events", events},
            {"clock", {
                {"text", simulationClock.getFormattedTime()},
                {"minutes", simulationClock.getNow()}
            }}
        };
        res.set_content(response.dump(2), "application/json");
    });

    // GET /api/log
    // Returns full simulation event log
    svr.Get("/api/log", [](const httplib::Request &, httplib::Response &res) {
        std::lock_guard<std::mutex> lock(g_appMutex);
        json response = {
            {"log", eventLog}
        };
        res.set_content(response.dump(2), "application/json");
    });

    // POST /api/reset-demo
    // Resets simulation state and reloads demo data
    svr.Post("/api/reset-demo", [](const httplib::Request &, httplib::Response &res) {
        std::lock_guard<std::mutex> lock(g_appMutex);
        seedDemoData();
        json response = {
            {"success", true},
            {"message", "Demo data reset successfully."},
            {"clock", {
                {"text", simulationClock.getFormattedTime()},
                {"minutes", simulationClock.getNow()}
            }}
        };
        res.set_content(response.dump(2), "application/json");
    });

    cout << "\n============================================\n";
    cout << " SMART FOOD REDISTRIBUTION SERVER\n";
    cout << " Listening on http://127.0.0.1:" << port << "\n";
    cout << " Endpoints available:\n";
    cout << "   GET  /api/state\n";
    cout << "   POST /api/advance {minutes}\n";
    cout << "   POST /api/advance-next-event\n";
    cout << "   GET  /api/log\n";
    cout << "   POST /api/reset-demo\n";
    cout << " Press Ctrl+C to stop.\n";
    cout << "============================================\n";

    svr.listen("127.0.0.1", port);
}

// =============================================
// 17. CONSOLE USER INTERFACE (FOR --console MODE)
// =============================================

int readInt(string message)
{
    while (true)
    {
        cout << message;
        string input;
        getline(cin, input);

        stringstream ss(input);
        int value;
        char extra;

        if (ss >> value && !(ss >> extra))
        {
            return value;
        }

        cout << "Invalid input. Enter a whole number.\n";
    }
}

double readPositiveDouble(string message)
{
    while (true)
    {
        cout << message;
        string input;
        getline(cin, input);

        stringstream ss(input);
        double value;
        char extra;

        if (ss >> value &&
            !(ss >> extra) &&
            value >= MIN_FOOD_QTY)
        {
            return value;
        }

        cout << "Enter a valid quantity greater than or equal to " << MIN_FOOD_QTY << ".\n";
    }
}

string readNonEmpty(string message)
{
    while (true)
    {
        cout << message;
        string value;
        getline(cin, value);

        if (!value.empty())
        {
            return value;
        }

        cout << "This field cannot be empty.\n";
    }
}

string readPhone()
{
    while (true)
    {
        string phone = readNonEmpty("Enter 10-digit phone number: ");
        bool valid = phone.length() == 10;

        for (char c : phone)
        {
            if (c < '0' || c > '9')
            {
                valid = false;
                break;
            }
        }

        if (valid)
        {
            return phone;
        }

        cout << "Invalid phone number.\n";
    }
}

bool validLocation(const string &location)
{
    static const unordered_set<string> locations = {
        "L001", "L002", "L003", "L004", "L005",
        "L006", "L007", "L008", "L009", "L010"};

    return locations.find(location) != locations.end();
}

string readLocation()
{
    while (true)
    {
        string location = readNonEmpty("Enter location ID (L001-L010): ");
        if (validLocation(location))
        {
            return location;
        }

        cout << "Invalid location ID.\n";
    }
}

void testShortestDistance()
{
    cout << "\n--- SHORTEST DISTANCE TEST ---\n";
    string source = readLocation();
    string destination = readLocation();

    double distance = locationGraph.shortestDistance(source, destination);

    if (distance < 0)
    {
        cout << "No route found between these locations.\n";
    }
    else
    {
        cout << "Shortest distance: " << distance << " km\n";
    }
}

void testTravelTime()
{
    cout << "\n--- VOLUNTEER TRAVEL TIME ---\n";
    cout << "Enter volunteer starting location:\n";
    string source = readLocation();

    cout << "Enter destination location:\n";
    string destination = readLocation();

    double distance = locationGraph.shortestDistance(source, destination);

    if (distance < 0)
    {
        cout << "No route found between these locations.\n";
        return;
    }

    int travelTime = calculateTravelTime(distance);
    cout << "\nShortest Distance: " << distance << " km\n";
    cout << "Estimated Travel Time: " << travelTime << " minutes\n";
}

void testVolunteerFeasibility()
{
    cout << "\n--- VOLUNTEER FEASIBILITY TEST ---\n";

    string donationID = readNonEmpty("Enter Donation ID: ");
    FoodDonation *donation = donationStore.find(donationID);

    if (donation == nullptr)
    {
        cout << "Donation not found!\n";
        return;
    }

    string receiverID = readNonEmpty("Enter Receiver ID: ");
    shared_ptr<Receiver> *receiverPtr = receiverStore.find(receiverID);

    if (receiverPtr == nullptr)
    {
        cout << "Receiver not found!\n";
        return;
    }

    int totalTravelTime = 0;
    string volunteerID = findFeasibleVolunteer(
        *donation,
        **receiverPtr,
        totalTravelTime);

    if (volunteerID.empty())
    {
        cout << "\nNo available volunteer can complete this delivery before expiry.\n";
        return;
    }

    cout << "\nSuitable volunteer found!\n";
    cout << "Volunteer ID: " << volunteerID << "\n";
    cout << "Total Travel Time: " << totalTravelTime << " minutes\n";
    cout << "Delivery can finish before food expiry.\n";
}

void allocateDonation()
{
    cout << "\n--- FOOD DONATION ALLOCATION ---\n";

    string donationID = readNonEmpty("Enter Donation ID: ");
    FoodDonation *donation = donationStore.find(donationID);

    if (!donation)
    {
        cout << "Donation not found!\n";
        return;
    }

    if (simulationClock.getNow() >= donation->expiryTime || donation->status == DonationStatus::EXPIRED)
    {
        donation->status = DonationStatus::EXPIRED;
        cout << "\nERROR: This donation has expired.\n";
        cout << "Allocation cancelled.\n";
        return;
    }

    if (donation->remainingQty < MIN_FOOD_QTY)
    {
        cout << "Not enough food remaining for allocation.\n";
        return;
    }

    Donor *donor = donorStore.find(donation->donorID);
    if (!donor)
    {
        cout << "Donor not found!\n";
        return;
    }

    int deliveryCount = 0;

    while (donation->remainingQty >= MIN_FOOD_QTY)
    {
        shared_ptr<Receiver> receiver = selectBestReceiver(*donation);
        if (!receiver)
        {
            cout << "\nNo more suitable receivers available.\n";
            break;
        }

        int totalTravelTime = 0;
        string volunteerID = findFeasibleVolunteer(*donation, *receiver, totalTravelTime);

        if (volunteerID.empty())
        {
            cout << "\nNo feasible volunteer available for " << receiver->name << ".\n";
            break;
        }

        Volunteer *volunteer = volunteerStore.find(volunteerID);
        if (!volunteer)
        {
            cout << "Volunteer not found!\n";
            break;
        }

        double allocationQty = min(donation->remainingQty, receiver->remainingNeedQty);
        if (allocationQty < MIN_FOOD_QTY)
        {
            break;
        }

        double pickupDistance = locationGraph.shortestDistance(volunteer->currentLocation, donor->locationId);
        double deliveryDistance = locationGraph.shortestDistance(donor->locationId, receiver->locationId);

        if (pickupDistance < 0 || deliveryDistance < 0)
        {
            cout << "Route not available.\n";
            break;
        }

        int pickupTravelTime = calculateTravelTime(pickupDistance);
        int currentTime = simulationClock.getNow();
        int completionTime = currentTime + totalTravelTime;

        if (completionTime > donation->expiryTime)
        {
            cout << "Donation may expire before delivery.\n";
            break;
        }

        Delivery delivery;
        delivery.deliveryID = idGenerator.generateID("T");
        delivery.donationID = donationID;
        delivery.receiverID = receiver->receiverID;
        delivery.volunteerID = volunteerID;
        delivery.qty = allocationQty;
        delivery.status = DeliveryStatus::ASSIGNED;
        delivery.pickupTime = currentTime + pickupTravelTime;
        delivery.completionTime = completionTime;

        if (!deliveryStore.insert(delivery.deliveryID, delivery))
        {
            cout << "Could not create delivery.\n";
            break;
        }

        SimulationEvent pickupEvent;
        pickupEvent.eventTime = delivery.pickupTime;
        pickupEvent.deliveryID = delivery.deliveryID;
        pickupEvent.eventType = PICKUP_EVENT;
        eventHeap.push(pickupEvent);

        SimulationEvent completionEvent;
        completionEvent.eventTime = delivery.completionTime;
        completionEvent.deliveryID = delivery.deliveryID;
        completionEvent.eventType = DELIVERY_EVENT;
        eventHeap.push(completionEvent);

        cout << "Pickup and delivery events scheduled!\n";

        donation->remainingQty -= allocationQty;
        receiver->remainingNeedQty -= allocationQty;

        if (donation->remainingQty <= 0.000001)
        {
            donation->remainingQty = 0;
            donation->status = DonationStatus::FULLY_ALLOCATED;
        }
        else
        {
            donation->status = DonationStatus::PARTIALLY_ALLOCATED;
        }

        volunteer->freeAt = completionTime;

        logEvent("Delivery " + delivery.deliveryID +
                 " created for donation " + donationID +
                 ". Quantity: " + to_string(allocationQty) + " kg.");

        deliveryCount++;

        cout << "\n--- DELIVERY CREATED ---\n";
        cout << "Delivery ID: " << delivery.deliveryID << "\n";
        cout << "Receiver: " << receiver->name << "\n";
        cout << "Volunteer: " << volunteerID << "\n";
        cout << "Allocated Quantity: " << allocationQty << " kg\n";
        cout << "Remaining Donation: " << donation->remainingQty << " kg\n";
        cout << "Remaining Receiver Need: " << receiver->remainingNeedQty << " kg\n";
    }

    cout << "\n================================\n";
    cout << "ALLOCATION PROCESS COMPLETED\n";
    cout << "Total Deliveries Created: " << deliveryCount << "\n";
    cout << "Unallocated Food: " << donation->remainingQty << " kg\n";
    cout << "================================\n";
}

void testGreedySelection()
{
    cout << "\n--- TEST GREEDY MATCHING ---\n";
    string donationID = readNonEmpty("Enter Donation ID: ");
    FoodDonation *donation = donationStore.find(donationID);

    if (donation == nullptr)
    {
        cout << "Donation not found!\n";
        return;
    }

    if (donation->remainingQty < MIN_FOOD_QTY)
    {
        cout << "Insufficient remaining quantity for delivery.\n";
        return;
    }

    shared_ptr<Receiver> selected = selectBestReceiver(*donation);
    if (selected == nullptr)
    {
        cout << "\nNo suitable receiver could be selected.\n";
    }
}

void registerNGO()
{
    cout << "\n--- NGO REGISTRATION ---\n";
    string name = readNonEmpty("Enter NGO name: ");
    string phone = readPhone();
    string location = readLocation();
    string food = readNonEmpty("Enter required food type: ");
    double quantity = readPositiveDouble("Enter required quantity (kg): ");

    cout << "\nNeed Priority:\n";
    cout << "1. Normal\n";
    cout << "2. High\n";
    cout << "3. Emergency\n";

    int choice;
    while (true)
    {
        choice = readInt("Enter priority: ");
        if (choice >= 1 && choice <= 3)
        {
            break;
        }
        cout << "Choose between 1 and 3.\n";
    }

    NeedPriority priority = static_cast<NeedPriority>(choice);
    string id = idGenerator.generateID("R");

    shared_ptr<Receiver> receiver =
        make_shared<NGO>(id, name, phone, location, food, quantity, priority);

    if (receiverStore.insert(id, receiver))
    {
        cout << "\nNGO registered successfully!\n";
        cout << "Generated Receiver ID: " << id << endl;
    }
    else
    {
        cout << "\nNGO registration failed!\n";
    }
}

void registerDonor()
{
    Donor d;
    cout << "\n--- Register Donor ---\n";
    d.donorID = idGenerator.generateID("D");
    d.name = readNonEmpty("Enter donor name: ");
    d.phone = readPhone();
    d.locationId = readLocation();

    if (donorStore.insert(d.donorID, d))
    {
        cout << "\nDonor registered successfully!\n";
        cout << "Donor ID: " << d.donorID << "\n";
    }
    else
    {
        cout << "Donor registration failed!\n";
    }
}

void registerVolunteer()
{
    Volunteer v;
    cout << "\n--- Register Volunteer ---\n";
    v.volunteerID = idGenerator.generateID("V");
    v.name = readNonEmpty("Enter volunteer name: ");
    v.phone = readPhone();
    v.currentLocation = readLocation();
    v.freeAt = 0;

    if (volunteerStore.insert(v.volunteerID, v))
    {
        cout << "\nVolunteer registered successfully!\n";
        cout << "Volunteer ID: " << v.volunteerID << "\n";
    }
    else
    {
        cout << "Volunteer registration failed!\n";
    }
}

void registerDonation()
{
    FoodDonation f;
    cout << "\n--- Register Food Donation ---\n";
    f.donationID = idGenerator.generateID("F");
    f.donorID = readNonEmpty("Enter Donor ID: ");

    if (!donorStore.contains(f.donorID))
    {
        cout << "Donor not found! Please register the donor first.\n";
        return;
    }

    f.foodType = readNonEmpty("Enter food type: ");
    f.totalQty = readPositiveDouble("Enter food quantity (minimum 2 kg): ");
    f.remainingQty = f.totalQty;

    int expiryMinutes = readInt("Enter expiry time in minutes from now: ");
    while (expiryMinutes <= 0)
    {
        cout << "Expiry time must be greater than zero.\n";
        expiryMinutes = readInt("Enter expiry time in minutes from now: ");
    }

    f.expiryTime = simulationClock.getNow() + expiryMinutes;

    int choice = readInt("Is the food ready to eat? (1 = Yes, 0 = No): ");
    while (choice != 0 && choice != 1)
    {
        cout << "Enter 1 for Yes or 0 for No.\n";
        choice = readInt("Is the food ready to eat? (1 = Yes, 0 = No): ");
    }

    f.readyToEat = (choice == 1);
    f.status = DonationStatus::AVAILABLE;

    if (donationStore.insert(f.donationID, f))
    {
        donationExpiryHeap.push(f.expiryTime, f.donationID);
        cout << "\nFood donation registered successfully!\n";
        cout << "Donation ID: " << f.donationID << "\n";
        cout << "Quantity: " << f.totalQty << " kg\n";
    }
    else
    {
        cout << "Donation registration failed!\n";
    }
}

void viewAllDonations()
{
    cout << "\n--- ALL FOOD DONATIONS ---\n";
    vector<FoodDonation> donations = donationStore.getAll();

    if (donations.empty())
    {
        cout << "No food donations found.\n";
        return;
    }

    for (const auto &f : donations)
    {
        cout << "\nDonation ID: " << f.donationID;
        cout << "\nDonor ID: " << f.donorID;
        cout << "\nFood Type: " << f.foodType;
        cout << "\nTotal Quantity: " << f.totalQty << " kg";
        cout << "\nRemaining Quantity: " << f.remainingQty << " kg";
        cout << "\nExpiry Time: " << f.expiryTime << " (" << Clock::formatTime(f.expiryTime) << ")";
        cout << "\nReady to Eat: " << (f.readyToEat ? "Yes" : "No");
        cout << "\nStatus: ";

        switch (f.status)
        {
        case DonationStatus::AVAILABLE: cout << "AVAILABLE"; break;
        case DonationStatus::WAITING: cout << "WAITING"; break;
        case DonationStatus::PARTIALLY_ALLOCATED: cout << "PARTIALLY ALLOCATED"; break;
        case DonationStatus::FULLY_ALLOCATED: cout << "FULLY ALLOCATED"; break;
        case DonationStatus::EXPIRED: cout << "EXPIRED"; break;
        }
        cout << "\n-----------------------------\n";
    }
}

void viewNextPriorityDonation()
{
    cout << "\n--- NEXT PRIORITY DONATION ---\n";
    DonationHeapNode next;

    if (!donationExpiryHeap.peek(next))
    {
        cout << "No donations available in the priority queue.\n";
        return;
    }

    FoodDonation *f = donationStore.find(next.donationID);
    if (f == nullptr)
    {
        cout << "Donation record not found.\n";
        return;
    }

    cout << "Donation ID: " << f->donationID << "\n";
    cout << "Food Type: " << f->foodType << "\n";
    cout << "Quantity: " << f->remainingQty << " kg\n";
    cout << "Expiry Time: " << f->expiryTime << " (" << Clock::formatTime(f->expiryTime) << ")\n";
    cout << "\nThis donation has the earliest expiry time.\n";
}

void searchReceiver()
{
    cout << "\n--- SEARCH RECEIVER ---\n";
    string id = readNonEmpty("Enter Receiver ID: ");
    shared_ptr<Receiver> *ptr = receiverStore.find(id);

    if (ptr == nullptr)
    {
        cout << "Receiver not found.\n";
        return;
    }

    Receiver *r = ptr->get();
    cout << "\nReceiver Details\n";
    cout << "ID: " << r->receiverID << endl;
    cout << "Name: " << r->name << endl;
    cout << "Type: " << r->getReceiverType() << endl;
    cout << "Phone: " << r->phone << endl;
    cout << "Location: " << r->locationId << endl;
    cout << "Food: " << r->foodType << endl;
    cout << "Required Quantity: " << r->requiredQty << " kg\n";
    cout << "Remaining Need: " << r->remainingNeedQty << " kg\n";
}

void viewAllDeliveries()
{
    cout << "\n========== DELIVERY TRACKING ==========\n";
    vector<Delivery> deliveries = deliveryStore.getAll();

    if (deliveries.empty())
    {
        cout << "No deliveries found!\n";
        return;
    }

    for (const auto &delivery : deliveries)
    {
        cout << "\n-----------------------------------\n";
        cout << "Delivery ID: " << delivery.deliveryID << "\n";
        cout << "Donation ID: " << delivery.donationID << "\n";
        cout << "Receiver ID: " << delivery.receiverID << "\n";
        cout << "Volunteer ID: " << delivery.volunteerID << "\n";
        cout << "Quantity: " << delivery.qty << " kg\n";
        cout << "Status: " << getDeliveryStatusName(delivery.status) << "\n";
        cout << "Pickup Time: " << delivery.pickupTime << " (" << Clock::formatTime(delivery.pickupTime) << ")\n";
        cout << "Completion Time: " << delivery.completionTime << " (" << Clock::formatTime(delivery.completionTime) << ")\n";
    }

    cout << "\nTotal Deliveries: " << deliveries.size() << "\n";
    cout << "=======================================\n";
}

void viewEventLog()
{
    cout << "\n========== SIMULATION EVENT LOG ==========\n";
    if (eventLog.empty())
    {
        cout << "No events recorded yet.\n";
        return;
    }

    for (size_t i = 0; i < eventLog.size(); i++)
    {
        cout << i + 1 << ". " << eventLog[i] << "\n";
    }

    cout << "\nTotal Events: " << eventLog.size() << "\n";
    cout << "==========================================\n";
}

void runTests()
{
    cout << "\n--- RUNNING BASIC TESTS ---\n";

    RecordStore<int> testStore;
    assert(testStore.insert("A001", 100));
    assert(!testStore.insert("A001", 200));

    int *value = testStore.find("A001");
    assert(value != nullptr);
    assert(*value == 100);

    assert(testStore.update("A001", 200));
    assert(*testStore.find("A001") == 200);

    assert(testStore.remove("A001"));
    assert(testStore.find("A001") == nullptr);

    IDGenerator testGenerator;
    assert(testGenerator.generateID("D") == "D001");
    assert(testGenerator.generateID("D") == "D002");

    Clock testClock;
    assert(testClock.getNow() == 0);
    assert(testClock.advanceBy(30));
    assert(testClock.getNow() == 30);
    assert(!testClock.advanceBy(0));

    // Test Clock::formatTime
    assert(Clock::formatTime(0) == "Day 1, 14:00");
    assert(Clock::formatTime(60) == "Day 1, 15:00");
    assert(Clock::formatTime(1440) == "Day 2, 14:00");

    cout << "All basic tests passed!\n";
}

void runConsoleMenu()
{
    while (true)
    {
        cout << "\n====================================\n";
        cout << " SMART FOOD REDISTRIBUTION NETWORK\n";
        cout << "====================================\n";
        cout << "Current Time: " << simulationClock.getFormattedTime() << "\n";

        cout << "\n1. Register NGO";
        cout << "\n2. Search Receiver";
        cout << "\n3. View Receiver Count";
        cout << "\n4. Advance Simulation Clock";
        cout << "\n5. Run Basic Tests";
        cout << "\n6. Exit";
        cout << "\n7. Register Donor\n";
        cout << "8. Register Volunteer\n";
        cout << "9. Register Food Donation\n";
        cout << "10. View All Food Donations\n";
        cout << "11. View Next Priority Donation\n";
        cout << "12. Find Shortest Distance\n";
        cout << "13. Calculate Volunteer Travel Time\n";
        cout << "14. Greedy Receiver Selection\n";
        cout << "15. Check Volunteer Feasibility\n";
        cout << "16. Allocate Food Donation\n";
        cout << "17. Reset and Load Demo Data\n";
        cout << "18. View All Deliveries\n";
        cout << "19. View Simulation Event Log\n";

        cout << "\n";
        int choice = readInt("\nEnter your choice: ");

        switch (choice)
        {
        case 1:
            registerNGO();
            break;
        case 2:
            searchReceiver();
            break;
        case 3:
            cout << "Total Receivers: " << receiverStore.size() << endl;
            break;
        case 4:
        {
            int minutes = readInt("Advance clock by how many minutes? ");
            if (minutes > 0)
            {
                int targetTime = simulationClock.getNow() + minutes;
                vector<string> events = processEventsUntil(targetTime);
                for (const auto &e : events)
                {
                    cout << e << "\n";
                }
                cout << "\nClock updated: " << simulationClock.getFormattedTime() << endl;
            }
            else
            {
                cout << "Enter a positive number of minutes.\n";
            }
            break;
        }
        case 5:
            runTests();
            break;
        case 6:
            cout << "Exiting application. Goodbye!\n";
            return;
        case 7:
            registerDonor();
            break;
        case 8:
            registerVolunteer();
            break;
        case 9:
            registerDonation();
            break;
        case 10:
            viewAllDonations();
            break;
        case 11:
            viewNextPriorityDonation();
            break;
        case 12:
            testShortestDistance();
            break;
        case 13:
            testTravelTime();
            break;
        case 14:
            testGreedySelection();
            break;
        case 15:
            testVolunteerFeasibility();
            break;
        case 16:
            allocateDonation();
            break;
        case 17:
        {
            cout << "\nWARNING: This will delete all existing records!\n";
            int confirm = readInt("Continue? (1 = Yes, 0 = No): ");
            if (confirm == 1)
            {
                seedDemoData();
                cout << "Demo data reset successfully!\n";
            }
            else
            {
                cout << "Demo reset cancelled.\n";
            }
            break;
        }
        case 18:
            viewAllDeliveries();
            break;
        case 19:
            viewEventLog();
            break;
        default:
            cout << "Invalid menu choice.\n";
        }
    }
}

// =============================================
// 18. MAIN FUNCTION
// =============================================

int main(int argc, char *argv[])
{
    // Initialize simulation with demo data
    seedDemoData();

    bool consoleMode = false;
    for (int i = 1; i < argc; ++i)
    {
        if (string(argv[i]) == "--console")
        {
            consoleMode = true;
            break;
        }
    }

    if (consoleMode)
    {
        runConsoleMenu();
        return 0;
    }

    // Default: run C++ HTTP server on localhost:8080
    startServer(8080);
    return 0;
}
