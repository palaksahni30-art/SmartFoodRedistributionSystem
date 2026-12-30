Never edit or delete main_backup.cpp. Work only in main.cpp and new files.

I'm a 2nd-year BTech CSE student building a Data Structures course project in C++: "Smart Food Redistribution Network". I'm working alone, I must be able to explain every part in my viva, and my marks come from the data structures and algorithms. I have attached my current main.cpp (single file, about 1,700 lines, console menu). I want a UI for it.

GOAL
Keep ALL data structures and algorithms in C++ (hash-table-based RecordStore, DonationExpiryMinHeap, EventMinHeap, LocationGraph with Dijkstra, greedy receiver selection, partial allocation, simulated clock with event processing). Add a thin UI layer on top. Do not re-implement any logic in JavaScript.

ARCHITECTURE
- C++17 backend that runs a local HTTP server on localhost:8080 using single-header libraries only: cpp-httplib and nlohmann/json (tell me exactly where to download httplib.h and json.hpp and which folder to put them in). No installers, no package managers, no build tools.
- Frontend: plain HTML, CSS and vanilla JavaScript in a web/ folder, served by the C++ server. No frameworks, no npm, and NO CDN links (it must work offline during my demo).
- Give me exact compile and run commands for Windows (MinGW g++, including the needed -lws2_32 flag) and for Linux/macOS.
- Keep the old console menu working behind a command-line flag (--console).

REFACTOR RULES
1. Do not change the logic or structure of: DonationExpiryMinHeap, EventMinHeap, LocationGraph::shortestDistance, RecordStore, the scoring formula and the event-processing order. You may ADD: LocationGraph::shortestPath (returns the list of locations, using a parent map, so the UI can draw routes); toVector() on both heaps and a bucket/entry view on the record store (for the Data Structure Inspector); sorting by ID in getAll() so results are deterministic.
2. Move logic out of the console functions: no cin/cout inside code the API calls. Functions should take parameters and return result structs. Anything the console version prints during matching (candidates, distances, scores, chosen receiver, chosen volunteer) should be captured as a "trace" list and returned in the API response.
3. Add the missing features: (a) "Allocate most urgent donation": peek the expiry heap, pop and skip donations that are FULLY_ALLOCATED or EXPIRED, then allocate the first real one; (b) lowercase and trim food types on input so "Rice" and "rice" match; (c) receiver registration with a type choice (NGO, Community Kitchen, Street Spot); (d) remove manual delivery status updates and the CANCELLED state, since the clock drives all status changes; (e) add total kg delivered and total kg wasted counters, updated when events are processed.
4. All validation happens server-side. Errors return HTTP 400 with {"error": "plain-language message"}. Add a global mutex around request handlers.

API (JSON)
GET /api/state (clock text and raw minutes, counters, all donations, receivers, volunteers, deliveries, stats)
POST /api/donors, /api/receivers, /api/volunteers, /api/donations
POST /api/allocate (optional donationID; if absent, use most urgent) returns deliveries created, leftover kg, and the trace
POST /api/advance {minutes}, POST /api/advance-next-event (returns the list of events that fired)
GET /api/distance?from=L001&to=L005 (distance, minutes, path)
GET /api/log
GET /api/inspector (expiry heap as array and tree, event heap, record store contents, graph adjacency list)
POST /api/reset-demo

UI PAGES (tabs in one page, clean light card layout, colored status badges, responsive)
1. Dashboard: simulated clock with an "Advance" control (+15, +30, +60, custom) and "Jump to next event"; stat cards (donations, kg delivered, kg wasted, active deliveries); the most urgent donation with a countdown to expiry.
2. Register: four forms (donor, receiver with type, volunteer, donation). Location is a dropdown of L001-L010. Show server errors inline.
3. Donations / Receivers / Volunteers / Deliveries: tables with status badges. Expiry shown as "Day 1, 17:00 (in 2h 10m)". Deliveries show a small timeline: Assigned, Picked up, Delivered.
4. Map: SVG graph of the 10 locations with fixed hand-chosen coordinates, road distances on edges, and markers for donors, receivers and volunteers. Selecting a delivery or entering two locations highlights the Dijkstra route.
5. Smart Match: a button "Allocate most urgent donation" that shows the step-by-step trace (candidates, distance, score breakdown, chosen receiver, volunteer, leftover) and the created deliveries.
6. Event log: a live feed that updates after every advance.
7. Data Structure Inspector (important for my viva): shows the expiry min-heap as both an array and a tree, the event heap, the hash-table buckets, and the graph's adjacency list, each with a one-line explanation of the operation and its time complexity.

PROCESS
Build in stages and stop after each so I can test: (1) refactor plus /api/state, /api/advance and /api/reset-demo, tested with curl; (2) read-only dashboard and tables; (3) registration forms; (4) map and smart match trace; (5) inspector. After each stage tell me what to run and what I should see.

TEACHING REQUIREMENTS
- Use simple code with plain-language comments. No fancy C++ tricks I can't explain.
- At the end, give me a short viva cheat sheet: which UI feature demonstrates which data structure, and its complexity.
- If you find a bug in my existing code, tell me and show the fix instead of silently changing it.