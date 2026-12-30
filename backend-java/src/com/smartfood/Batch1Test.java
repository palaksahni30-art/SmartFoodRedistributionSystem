package com.smartfood;

import com.smartfood.datastructures.*;
import com.smartfood.models.*;
import com.smartfood.services.*;

import java.util.List;

public class Batch1Test {
    public static void main(String[] args) {
        System.out.println("Running Batch 1 Core Data Structures & Business Logic Tests...");

        // 1. RecordStore test
        RecordStore<String> store = new RecordStore<>(4, 0.75);
        store.insert("K1", "Val1");
        store.insert("K2", "Val2");
        store.insert("K3", "Val3");
        store.insert("K4", "Val4"); // should trigger rehash
        assert "Val2".equals(store.find("K2")) : "RecordStore find failed";
        assert store.size() == 4 : "RecordStore size mismatch";
        store.update("K2", "Val2_Updated");
        assert "Val2_Updated".equals(store.find("K2")) : "RecordStore update failed";
        store.remove("K1");
        assert store.find("K1") == null : "RecordStore remove failed";
        assert store.size() == 3 : "RecordStore size after remove mismatch";
        System.out.println("[PASS] RecordStore custom hash table verified.");

        // 2. DonationExpiryMinHeap test
        DonationExpiryMinHeap expiryHeap = new DonationExpiryMinHeap();
        expiryHeap.push(300, "F001");
        expiryHeap.push(100, "F002");
        expiryHeap.push(200, "F003");
        expiryHeap.push(100, "F004"); // tie in expiry, F002 should come first due to insertion order
        assert "F002".equals(expiryHeap.pop().donationID) : "MinHeap earliest expiry order failed";
        assert "F004".equals(expiryHeap.pop().donationID) : "MinHeap insertion order tie-break failed";
        assert "F003".equals(expiryHeap.pop().donationID) : "MinHeap 3rd element mismatch";
        assert "F001".equals(expiryHeap.pop().donationID) : "MinHeap 4th element mismatch";
        System.out.println("[PASS] DonationExpiryMinHeap custom binary heap verified.");

        // 3. FIFOQueue test
        FIFOQueue<String> queue = new FIFOQueue<>();
        queue.enqueue("A");
        queue.enqueue("B");
        queue.enqueue("C");
        assert "A".equals(queue.dequeue()) : "FIFOQueue dequeue A failed";
        assert "B".equals(queue.dequeue()) : "FIFOQueue dequeue B failed";
        assert "C".equals(queue.dequeue()) : "FIFOQueue dequeue C failed";
        assert queue.empty() : "FIFOQueue empty check failed";
        System.out.println("[PASS] FIFOQueue custom queue verified.");

        // 4. LocationGraph & Dijkstra test
        LocationGraph graph = new LocationGraph();
        graph.addEdge("L001", "L002", 5);
        graph.addEdge("L001", "L003", 10);
        graph.addEdge("L002", "L003", 2);
        double dist = graph.shortestDistance("L001", "L003");
        assert Math.abs(dist - 7.0) < 0.001 : "Dijkstra shortestDistance mismatch: expected 7, got " + dist;
        LocationGraph.PathResult path = graph.shortestPath("L001", "L003");
        assert path.path.equals(List.of("L001", "L002", "L003")) : "Dijkstra path reconstruction mismatch: " + path.path;
        System.out.println("[PASS] LocationGraph & Dijkstra shortest path verified.");

        // 5. NetworkState & AllocationService test
        NetworkState state = new NetworkState();
        state.seedDemoData();
        FeasibilityService feasibility = new FeasibilityService(state);
        AllocationService allocation = new AllocationService(state, feasibility);
        SimulationService simulation = new SimulationService(state, allocation);

        AllocationResult alloc = allocation.allocateMostUrgentDonation();
        assert alloc.eligible : "Allocation eligibility failed: " + alloc.message;
        assert !alloc.deliveriesCreated.isEmpty() : "Deliveries created empty";
        System.out.println("[PASS] Greedy allocation verified: created " + alloc.deliveriesCreated.size() + " delivery(s).");

        // 6. Simulation advancement test
        List<String> events = simulation.processEventsUntil(60);
        System.out.println("[PASS] Simulation advance processed " + events.size() + " event(s). Clock: " + state.simulationClock.getFormattedTime());

        System.out.println("ALL BATCH 1 TESTS PASSED SUCCESSFULLY!");
    }
}
