package com.smartfood.server;

import com.google.gson.*;
import com.smartfood.datastructures.*;
import com.smartfood.models.*;
import com.smartfood.services.*;
import com.smartfood.utils.Clock;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.Executors;

public class ApiServer {

    private final int port;
    private final NetworkState state;
    private final FeasibilityService feasibilityService;
    private final AllocationService allocationService;
    private final SimulationService simulationService;
    private final File webDir;
    private HttpServer server;
    private final Gson gson;

    public ApiServer(int port, NetworkState state, FeasibilityService feasibilityService,
                     AllocationService allocationService, SimulationService simulationService, File webDir) {
        this.port = port;
        this.state = state;
        this.feasibilityService = feasibilityService;
        this.allocationService = allocationService;
        this.simulationService = simulationService;
        this.webDir = webDir;
        this.gson = new GsonBuilder().setPrettyPrinting().create();
    }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);

        // API Endpoints
        server.createContext("/api/state", this::handleGetState);
        server.createContext("/api/advance", this::handlePostAdvance);
        server.createContext("/api/advance-next-event", this::handlePostAdvanceNextEvent);
        server.createContext("/api/log", this::handleGetLog);
        server.createContext("/api/reset-demo", this::handlePostResetDemo);
        server.createContext("/api/donors", this::handlePostDonors);
        server.createContext("/api/receivers", this::handlePostReceivers);
        server.createContext("/api/volunteers", this::handlePostVolunteers);
        server.createContext("/api/donations", this::handlePostDonations);
        server.createContext("/api/allocate", this::handlePostAllocate);
        server.createContext("/api/distance", this::handleGetDistance);
        server.createContext("/api/graph", this::handleGetGraph);
        server.createContext("/api/inspector", this::handleGetInspector);
        server.createContext("/api/settings", this::handlePostSettings);
        server.createContext("/api/retry-waiting", this::handlePostRetryWaiting);
        server.createContext("/api/emergency-requests", this::handlePostEmergencyRequests);

        // Static files fallback on root
        server.createContext("/", new StaticFileHandler(webDir));

        server.setExecutor(Executors.newFixedThreadPool(10));
        server.start();

        System.out.println("\n============================================");
        System.out.println(" SMART FOOD REDISTRIBUTION SERVER (JAVA)");
        System.out.println(" Listening on http://127.0.0.1:" + port);
        System.out.println(" Serving frontend from: " + webDir.getAbsolutePath());
        System.out.println(" Endpoints available:");
        System.out.println("   GET  /api/state");
        System.out.println("   POST /api/advance {minutes}");
        System.out.println("   POST /api/advance-next-event");
        System.out.println("   GET  /api/log");
        System.out.println("   POST /api/reset-demo");
        System.out.println("   POST /api/donors");
        System.out.println("   POST /api/receivers");
        System.out.println("   POST /api/volunteers");
        System.out.println("   POST /api/donations");
        System.out.println("   POST /api/allocate");
        System.out.println("   POST /api/settings");
        System.out.println("   POST /api/retry-waiting");
        System.out.println("   GET  /api/distance?from=L001&to=L003");
        System.out.println("   GET  /api/graph");
        System.out.println("   GET  /api/inspector");
        System.out.println(" Press Ctrl+C to stop.");
        System.out.println("============================================\n");
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    private void addCorsHeaders(HttpExchange exchange) {
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
    }

    private void sendJson(HttpExchange exchange, int statusCode, JsonElement json) throws IOException {
        addCorsHeaders(exchange);
        byte[] bytes = gson.toJson(json).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private void sendError(HttpExchange exchange, int statusCode, String message) throws IOException {
        JsonObject err = new JsonObject();
        err.addProperty("error", message);
        sendJson(exchange, statusCode, err);
    }

    private String readRequestBody(HttpExchange exchange) throws IOException {
        try (InputStream is = exchange.getRequestBody();
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = is.read(buf)) != -1) {
                baos.write(buf, 0, n);
            }
            return baos.toString(StandardCharsets.UTF_8);
        }
    }

    private Map<String, String> parseQueryParams(URI uri) {
        Map<String, String> map = new HashMap<>();
        String query = uri.getQuery();
        if (query == null || query.isEmpty()) {
            return map;
        }
        String[] pairs = query.split("&");
        for (String pair : pairs) {
            int idx = pair.indexOf("=");
            if (idx > 0) {
                String key = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8);
                String val = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8);
                map.put(key, val);
            }
        }
        return map;
    }

    // =============================================
    // JSON STATE BUILDER FOR REST API
    // =============================================
    public JsonObject buildStateJson() {
        JsonObject stateJson = new JsonObject();

        // 1. Clock details
        JsonObject clockJson = new JsonObject();
        clockJson.addProperty("text", state.simulationClock.getFormattedTime());
        clockJson.addProperty("minutes", state.simulationClock.getNow());
        stateJson.add("clock", clockJson);

        // 2. Compute active deliveries
        List<Delivery> deliveries = state.deliveryStore.getAll();
        int activeDeliveries = 0;
        for (Delivery d : deliveries) {
            if (d.getStatus() == DeliveryStatus.ASSIGNED || d.getStatus() == DeliveryStatus.PICKED_UP) {
                activeDeliveries++;
            }
        }

        // 3. System statistics
        JsonObject statsJson = new JsonObject();
        statsJson.addProperty("totalDonations", state.donationStore.size());
        statsJson.addProperty("totalReceivers", state.receiverStore.size());
        statsJson.addProperty("totalVolunteers", state.volunteerStore.size());
        statsJson.addProperty("totalDeliveries", state.deliveryStore.size());
        statsJson.addProperty("totalKgDelivered", state.totalKgDelivered);
        statsJson.addProperty("totalKgWasted", state.totalKgWasted);
        statsJson.addProperty("activeDeliveries", activeDeliveries);
        stateJson.add("stats", statsJson);

        // 3b. Donors list
        JsonArray donorsJson = new JsonArray();
        for (Donor d : state.donorStore.getAll()) {
            JsonObject obj = new JsonObject();
            obj.addProperty("donorID", d.getDonorID());
            obj.addProperty("name", d.getName());
            obj.addProperty("phone", d.getPhone());
            obj.addProperty("locationId", d.getLocationId());
            donorsJson.add(obj);
        }
        stateJson.add("donors", donorsJson);

        // 4. Donations list
        JsonArray donationsJson = new JsonArray();
        for (FoodDonation f : state.donationStore.getAll()) {
            JsonObject obj = new JsonObject();
            obj.addProperty("donationID", f.getDonationID());
            obj.addProperty("donorID", f.getDonorID());
            obj.addProperty("foodType", f.getFoodType());
            obj.addProperty("totalQty", f.getTotalQty());
            obj.addProperty("remainingQty", f.getRemainingQty());
            obj.addProperty("expiryTime", f.getExpiryTime());
            obj.addProperty("expiryTimeFormatted", Clock.formatTime(f.getExpiryTime()));
            obj.addProperty("readyToEat", f.isReadyToEat());
            obj.addProperty("status", f.getStatus().toDisplayString());
            donationsJson.add(obj);
        }
        stateJson.add("donations", donationsJson);

        // 5. Receivers list
        JsonArray receiversJson = new JsonArray();
        for (Receiver r : state.receiverStore.getAll()) {
            JsonObject obj = new JsonObject();
            obj.addProperty("receiverID", r.getReceiverID());
            obj.addProperty("name", r.getName());
            obj.addProperty("phone", r.getPhone());
            obj.addProperty("locationId", r.getLocationId());
            obj.addProperty("foodType", r.getFoodType());
            obj.addProperty("requiredQty", r.getRequiredQty());
            obj.addProperty("remainingNeedQty", r.getRemainingNeedQty());
            obj.addProperty("needPriority", r.getNeedPriority().getValue());
            obj.addProperty("needPriorityText", r.getNeedPriority().getText());
            obj.addProperty("receiverType", r.getReceiverType());
            receiversJson.add(obj);
        }
        stateJson.add("receivers", receiversJson);

        // 6. Volunteers list
        JsonArray volunteersJson = new JsonArray();
        for (Volunteer v : state.volunteerStore.getAll()) {
            JsonObject obj = new JsonObject();
            obj.addProperty("volunteerID", v.getVolunteerID());
            obj.addProperty("name", v.getName());
            obj.addProperty("phone", v.getPhone());
            obj.addProperty("currentLocation", v.getCurrentLocation());
            obj.addProperty("freeAt", v.getFreeAt());
            obj.addProperty("freeAtFormatted", Clock.formatTime(v.getFreeAt()));
            obj.addProperty("isAvailable", v.isAvailable(state.simulationClock.getNow()));
            volunteersJson.add(obj);
        }
        stateJson.add("volunteers", volunteersJson);

        // 7. Deliveries list
        JsonArray deliveriesJson = new JsonArray();
        for (Delivery d : deliveries) {
            JsonObject obj = new JsonObject();
            obj.addProperty("deliveryID", d.getDeliveryID());
            obj.addProperty("donationID", d.getDonationID());
            obj.addProperty("receiverID", d.getReceiverID());
            obj.addProperty("volunteerID", d.getVolunteerID());
            obj.addProperty("qty", d.getQty());
            obj.addProperty("status", d.getStatus().toDisplayString());
            obj.addProperty("pickupTime", d.getPickupTime());
            obj.addProperty("pickupTimeFormatted", Clock.formatTime(d.getPickupTime()));
            obj.addProperty("completionTime", d.getCompletionTime());
            obj.addProperty("completionTimeFormatted", Clock.formatTime(d.getCompletionTime()));
            deliveriesJson.add(obj);
        }
        stateJson.add("deliveries", deliveriesJson);

        // 8. Valid locations
        JsonArray locsJson = new JsonArray();
        for (String loc : NetworkState.VALID_LOCATIONS) {
            locsJson.add(loc);
        }
        // sort locations L001..L010
        List<String> sortedLocs = new ArrayList<>(NetworkState.VALID_LOCATIONS);
        Collections.sort(sortedLocs);
        JsonArray sortedLocsJson = new JsonArray();
        for (String loc : sortedLocs) {
            sortedLocsJson.add(loc);
        }
        stateJson.add("validLocations", sortedLocsJson);

        // 9. Settings
        JsonObject settingsJson = new JsonObject();
        settingsJson.addProperty("autoMatch", state.autoMatchEnabled);
        stateJson.add("settings", settingsJson);

        // 10. Waiting queue
        JsonArray waitingJson = new JsonArray();
        List<String> queueIds = state.waitingQueue.toVector();
        for (int i = 0; i < queueIds.size(); i++) {
            FoodDonation d = state.donationStore.find(queueIds.get(i));
            if (d == null) continue;

            boolean isExpired = (d.getStatus() == DonationStatus.EXPIRED || d.getExpiryTime() <= state.simulationClock.getNow());
            boolean isFull = (d.getStatus() == DonationStatus.FULLY_ALLOCATED || d.getRemainingQty() <= 0.000001);

            JsonObject obj = new JsonObject();
            obj.addProperty("position", i + 1);
            obj.addProperty("donationID", d.getDonationID());
            obj.addProperty("donorID", d.getDonorID());
            obj.addProperty("foodType", d.getFoodType());
            obj.addProperty("totalQty", d.getTotalQty());
            obj.addProperty("remainingQty", d.getRemainingQty());
            obj.addProperty("expiryTime", d.getExpiryTime());
            obj.addProperty("expiryFormatted", Clock.formatTime(d.getExpiryTime()));
            obj.addProperty("readyToEat", d.isReadyToEat());
            obj.addProperty("status", d.getStatus().toDisplayString());
            obj.addProperty("isStale", isExpired || isFull);
            waitingJson.add(obj);
        }
        stateJson.add("waitingQueue", waitingJson);

        return stateJson;
    }

    // =============================================
    // HANDLERS
    // =============================================

    // GET /api/state
    private void handleGetState(HttpExchange exchange) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(200, -1);
            return;
        }
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendError(exchange, 405, "Method Not Allowed");
            return;
        }
        synchronized (state) {
            sendJson(exchange, 200, buildStateJson());
        }
    }

    // POST /api/advance
    private void handlePostAdvance(HttpExchange exchange) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(200, -1);
            return;
        }
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendError(exchange, 405, "Method Not Allowed");
            return;
        }
        synchronized (state) {
            String bodyStr = readRequestBody(exchange);
            JsonObject body;
            try {
                body = JsonParser.parseString(bodyStr).getAsJsonObject();
            } catch (Exception e) {
                sendError(exchange, 400, "Invalid JSON body.");
                return;
            }

            if (!body.has("minutes") || !body.get("minutes").isJsonPrimitive() || !body.get("minutes").getAsJsonPrimitive().isNumber()) {
                sendError(exchange, 400, "Missing or invalid 'minutes' field. Integer required.");
                return;
            }

            int minutes;
            try {
                minutes = body.get("minutes").getAsInt();
            } catch (Exception e) {
                sendError(exchange, 400, "Missing or invalid 'minutes' field. Integer required.");
                return;
            }

            if (minutes <= 0) {
                sendError(exchange, 400, "Minutes must be a positive integer.");
                return;
            }

            int targetTime = state.simulationClock.getNow() + minutes;
            List<String> events = simulationService.processEventsUntil(targetTime);

            JsonObject resp = new JsonObject();
            resp.addProperty("success", true);
            JsonArray evArr = new JsonArray();
            for (String ev : events) evArr.add(ev);
            resp.add("events", evArr);

            JsonObject clockObj = new JsonObject();
            clockObj.addProperty("text", state.simulationClock.getFormattedTime());
            clockObj.addProperty("minutes", state.simulationClock.getNow());
            resp.add("clock", clockObj);

            sendJson(exchange, 200, resp);
        }
    }

    // POST /api/advance-next-event
    private void handlePostAdvanceNextEvent(HttpExchange exchange) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(200, -1);
            return;
        }
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendError(exchange, 405, "Method Not Allowed");
            return;
        }
        synchronized (state) {
            if (state.eventHeap.empty() && state.donationExpiryHeap.empty()) {
                sendError(exchange, 400, "No upcoming events scheduled in the simulation.");
                return;
            }

            List<String> events = simulationService.advanceToNextEvent();

            JsonObject resp = new JsonObject();
            resp.addProperty("success", true);
            JsonArray evArr = new JsonArray();
            for (String ev : events) evArr.add(ev);
            resp.add("events", evArr);

            JsonObject clockObj = new JsonObject();
            clockObj.addProperty("text", state.simulationClock.getFormattedTime());
            clockObj.addProperty("minutes", state.simulationClock.getNow());
            resp.add("clock", clockObj);

            sendJson(exchange, 200, resp);
        }
    }

    // GET /api/log
    private void handleGetLog(HttpExchange exchange) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(200, -1);
            return;
        }
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendError(exchange, 405, "Method Not Allowed");
            return;
        }
        synchronized (state) {
            JsonObject resp = new JsonObject();
            JsonArray logArr = new JsonArray();
            for (String s : state.eventLog) logArr.add(s);
            resp.add("log", logArr);
            sendJson(exchange, 200, resp);
        }
    }

    // POST /api/reset-demo
    private void handlePostResetDemo(HttpExchange exchange) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(200, -1);
            return;
        }
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendError(exchange, 405, "Method Not Allowed");
            return;
        }
        synchronized (state) {
            state.seedDemoData();

            JsonObject resp = new JsonObject();
            resp.addProperty("success", true);
            resp.addProperty("message", "Demo data reset successfully.");

            JsonObject clockObj = new JsonObject();
            clockObj.addProperty("text", state.simulationClock.getFormattedTime());
            clockObj.addProperty("minutes", state.simulationClock.getNow());
            resp.add("clock", clockObj);

            sendJson(exchange, 200, resp);
        }
    }

    // POST /api/donors
    private void handlePostDonors(HttpExchange exchange) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(200, -1);
            return;
        }
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendError(exchange, 405, "Method Not Allowed");
            return;
        }
        synchronized (state) {
            String bodyStr = readRequestBody(exchange);
            JsonObject body;
            try {
                body = JsonParser.parseString(bodyStr).getAsJsonObject();
            } catch (Exception e) {
                sendError(exchange, 400, "Malformed JSON body.");
                return;
            }

            try {
                // Name
                if (!body.has("name") || !body.get("name").isJsonPrimitive() || !body.get("name").getAsJsonPrimitive().isString()) {
                    sendError(exchange, 400, "Field 'name' is required and must be text.");
                    return;
                }
                String name = NetworkState.trim(body.get("name").getAsString());
                if (name.isEmpty()) {
                    sendError(exchange, 400, "Donor name cannot be empty.");
                    return;
                }
                if (name.length() > 50) {
                    sendError(exchange, 400, "Donor name must be at most 50 characters.");
                    return;
                }

                // Phone
                if (!body.has("phone") || !body.get("phone").isJsonPrimitive() || !body.get("phone").getAsJsonPrimitive().isString()) {
                    sendError(exchange, 400, "Field 'phone' is required and must be text.");
                    return;
                }
                String phone = NetworkState.trim(body.get("phone").getAsString());
                if (!NetworkState.isValidPhone(phone)) {
                    sendError(exchange, 400, "Phone number must be exactly 10 digits.");
                    return;
                }

                // Location
                String loc = "";
                if (body.has("locationId") && body.get("locationId").isJsonPrimitive()) {
                    loc = NetworkState.trim(body.get("locationId").getAsString());
                } else if (body.has("location") && body.get("location").isJsonPrimitive()) {
                    loc = NetworkState.trim(body.get("location").getAsString());
                } else {
                    sendError(exchange, 400, "Location field is required and must be text.");
                    return;
                }

                if (!NetworkState.validLocation(loc)) {
                    sendError(exchange, 400, "Location must be one of L001 to L010.");
                    return;
                }

                Donor d = new Donor();
                d.setDonorID(state.idGenerator.generateID("D"));
                d.setName(name);
                d.setPhone(phone);
                d.setLocationId(loc);

                if (!state.donorStore.insert(d.getDonorID(), d)) {
                    sendError(exchange, 400, "Failed to store donor record in database.");
                    return;
                }

                JsonObject result = new JsonObject();
                result.addProperty("donorID", d.getDonorID());
                result.addProperty("name", d.getName());
                result.addProperty("phone", d.getPhone());
                result.addProperty("locationId", d.getLocationId());
                sendJson(exchange, 200, result);
            } catch (Exception e) {
                sendError(exchange, 400, "Validation error: " + e.getMessage());
            }
        }
    }

    // POST /api/receivers
    private void handlePostReceivers(HttpExchange exchange) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(200, -1);
            return;
        }
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendError(exchange, 405, "Method Not Allowed");
            return;
        }
        synchronized (state) {
            String bodyStr = readRequestBody(exchange);
            JsonObject body;
            try {
                body = JsonParser.parseString(bodyStr).getAsJsonObject();
            } catch (Exception e) {
                sendError(exchange, 400, "Malformed JSON body.");
                return;
            }

            try {
                // Type
                String type = "";
                if (body.has("receiverType") && body.get("receiverType").isJsonPrimitive()) {
                    type = NetworkState.trim(body.get("receiverType").getAsString());
                } else if (body.has("type") && body.get("type").isJsonPrimitive()) {
                    type = NetworkState.trim(body.get("type").getAsString());
                } else {
                    sendError(exchange, 400, "Receiver type is required and must be text.");
                    return;
                }

                if (!"NGO".equals(type) && !"Community Kitchen".equals(type) && !"Street Spot".equals(type)) {
                    sendError(exchange, 400, "Receiver type must be one of: 'NGO', 'Community Kitchen', or 'Street Spot'.");
                    return;
                }

                // Name
                if (!body.has("name") || !body.get("name").isJsonPrimitive()) {
                    sendError(exchange, 400, "Field 'name' is required and must be text.");
                    return;
                }
                String name = NetworkState.trim(body.get("name").getAsString());
                if (name.isEmpty()) {
                    sendError(exchange, 400, "Receiver name cannot be empty.");
                    return;
                }
                if (name.length() > 50) {
                    sendError(exchange, 400, "Receiver name must be at most 50 characters.");
                    return;
                }

                // Phone
                if (!body.has("phone") || !body.get("phone").isJsonPrimitive()) {
                    sendError(exchange, 400, "Field 'phone' is required and must be text.");
                    return;
                }
                String phone = NetworkState.trim(body.get("phone").getAsString());
                if (!NetworkState.isValidPhone(phone)) {
                    sendError(exchange, 400, "Phone number must be exactly 10 digits.");
                    return;
                }

                // Location
                String loc = "";
                if (body.has("locationId") && body.get("locationId").isJsonPrimitive()) {
                    loc = NetworkState.trim(body.get("locationId").getAsString());
                } else if (body.has("location") && body.get("location").isJsonPrimitive()) {
                    loc = NetworkState.trim(body.get("location").getAsString());
                } else {
                    sendError(exchange, 400, "Location field is required and must be text.");
                    return;
                }

                if (!NetworkState.validLocation(loc)) {
                    sendError(exchange, 400, "Location must be one of L001 to L010.");
                    return;
                }

                // Food Type
                if (!body.has("foodType") || !body.get("foodType").isJsonPrimitive()) {
                    sendError(exchange, 400, "Field 'foodType' is required and must be text.");
                    return;
                }
                String foodType = NetworkState.normalizeFoodType(body.get("foodType").getAsString());
                if (foodType.isEmpty()) {
                    sendError(exchange, 400, "Food type cannot be empty.");
                    return;
                }

                // Required Quantity
                double qty = 0.0;
                if (body.has("requiredQty") && body.get("requiredQty").isJsonPrimitive()) {
                    qty = body.get("requiredQty").getAsDouble();
                } else if (body.has("quantity") && body.get("quantity").isJsonPrimitive()) {
                    qty = body.get("quantity").getAsDouble();
                } else {
                    sendError(exchange, 400, "Quantity field 'requiredQty' is required and must be a number.");
                    return;
                }

                if (qty < NetworkState.MIN_FOOD_QTY) {
                    sendError(exchange, 400, "Quantity must be at least 2 kg.");
                    return;
                }

                // Need Priority
                int prioVal = 0;
                if (body.has("needPriority") && body.get("needPriority").isJsonPrimitive()) {
                    prioVal = body.get("needPriority").getAsInt();
                } else if (body.has("priority") && body.get("priority").isJsonPrimitive()) {
                    prioVal = body.get("priority").getAsInt();
                } else {
                    sendError(exchange, 400, "Priority field 'priority' is required and must be an integer between 1 and 3.");
                    return;
                }

                if (prioVal < 1 || prioVal > 3) {
                    sendError(exchange, 400, "Receiver priority must be between 1 and 3 (1 = Normal, 2 = High, 3 = Emergency).");
                    return;
                }
                NeedPriority priority = NeedPriority.fromInt(prioVal);

                String id = state.idGenerator.generateID("R");
                Receiver receiver;
                if ("NGO".equals(type)) {
                    receiver = new NGO(id, name, phone, loc, foodType, qty, priority);
                } else if ("Community Kitchen".equals(type)) {
                    receiver = new CommunityKitchen(id, name, phone, loc, foodType, qty, priority);
                } else {
                    receiver = new StreetSpot(id, name, phone, loc, foodType, qty, priority);
                }

                if (!state.receiverStore.insert(receiver.getReceiverID(), receiver)) {
                    sendError(exchange, 400, "Failed to store receiver record in database.");
                    return;
                }

                if (state.autoMatchEnabled) {
                    allocationService.runWaitingQueuePass("new receiver " + receiver.getReceiverID() + " registered");
                }

                JsonObject result = new JsonObject();
                result.addProperty("receiverID", receiver.getReceiverID());
                result.addProperty("name", receiver.getName());
                result.addProperty("phone", receiver.getPhone());
                result.addProperty("locationId", receiver.getLocationId());
                result.addProperty("foodType", receiver.getFoodType());
                result.addProperty("requiredQty", receiver.getRequiredQty());
                result.addProperty("remainingNeedQty", receiver.getRemainingNeedQty());
                result.addProperty("needPriority", receiver.getNeedPriority().getValue());
                result.addProperty("needPriorityText", receiver.getNeedPriority().getText());
                result.addProperty("receiverType", receiver.getReceiverType());

                sendJson(exchange, 200, result);
            } catch (Exception e) {
                sendError(exchange, 400, "Validation error: " + e.getMessage());
            }
        }
    }

    // POST /api/volunteers
    private void handlePostVolunteers(HttpExchange exchange) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(200, -1);
            return;
        }
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendError(exchange, 405, "Method Not Allowed");
            return;
        }
        synchronized (state) {
            String bodyStr = readRequestBody(exchange);
            JsonObject body;
            try {
                body = JsonParser.parseString(bodyStr).getAsJsonObject();
            } catch (Exception e) {
                sendError(exchange, 400, "Malformed JSON body.");
                return;
            }

            try {
                if (!body.has("name") || !body.get("name").isJsonPrimitive()) {
                    sendError(exchange, 400, "Field 'name' is required and must be text.");
                    return;
                }
                String name = NetworkState.trim(body.get("name").getAsString());
                if (name.isEmpty()) {
                    sendError(exchange, 400, "Volunteer name cannot be empty.");
                    return;
                }
                if (name.length() > 50) {
                    sendError(exchange, 400, "Volunteer name must be at most 50 characters.");
                    return;
                }

                if (!body.has("phone") || !body.get("phone").isJsonPrimitive()) {
                    sendError(exchange, 400, "Field 'phone' is required and must be text.");
                    return;
                }
                String phone = NetworkState.trim(body.get("phone").getAsString());
                if (!NetworkState.isValidPhone(phone)) {
                    sendError(exchange, 400, "Phone number must be exactly 10 digits.");
                    return;
                }

                String loc = "";
                if (body.has("locationId") && body.get("locationId").isJsonPrimitive()) {
                    loc = NetworkState.trim(body.get("locationId").getAsString());
                } else if (body.has("currentLocation") && body.get("currentLocation").isJsonPrimitive()) {
                    loc = NetworkState.trim(body.get("currentLocation").getAsString());
                } else if (body.has("location") && body.get("location").isJsonPrimitive()) {
                    loc = NetworkState.trim(body.get("location").getAsString());
                } else {
                    sendError(exchange, 400, "Starting location field is required and must be text.");
                    return;
                }

                if (!NetworkState.validLocation(loc)) {
                    sendError(exchange, 400, "Location must be one of L001 to L010.");
                    return;
                }

                Volunteer v = new Volunteer();
                v.setVolunteerID(state.idGenerator.generateID("V"));
                v.setName(name);
                v.setPhone(phone);
                v.setCurrentLocation(loc);
                v.setFreeAt(0);

                if (!state.volunteerStore.insert(v.getVolunteerID(), v)) {
                    sendError(exchange, 400, "Failed to store volunteer record in database.");
                    return;
                }

                if (state.autoMatchEnabled) {
                    allocationService.runWaitingQueuePass("new volunteer " + v.getVolunteerID() + " registered");
                }

                JsonObject result = new JsonObject();
                result.addProperty("volunteerID", v.getVolunteerID());
                result.addProperty("name", v.getName());
                result.addProperty("phone", v.getPhone());
                result.addProperty("currentLocation", v.getCurrentLocation());
                result.addProperty("freeAt", v.getFreeAt());
                result.addProperty("freeAtFormatted", Clock.formatTime(v.getFreeAt()));
                result.addProperty("isAvailable", true);

                sendJson(exchange, 200, result);
            } catch (Exception e) {
                sendError(exchange, 400, "Validation error: " + e.getMessage());
            }
        }
    }

    // POST /api/donations
    private void handlePostDonations(HttpExchange exchange) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(200, -1);
            return;
        }
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendError(exchange, 405, "Method Not Allowed");
            return;
        }
        synchronized (state) {
            String bodyStr = readRequestBody(exchange);
            JsonObject body;
            try {
                body = JsonParser.parseString(bodyStr).getAsJsonObject();
            } catch (Exception e) {
                sendError(exchange, 400, "Malformed JSON body.");
                return;
            }

            try {
                if (!body.has("donorID") || !body.get("donorID").isJsonPrimitive()) {
                    sendError(exchange, 400, "Field 'donorID' is required and must be text.");
                    return;
                }
                String donorID = NetworkState.trim(body.get("donorID").getAsString());
                if (!state.donorStore.contains(donorID)) {
                    sendError(exchange, 400, "Donor ID '" + donorID + "' does not exist. Please select or register a valid donor first.");
                    return;
                }

                if (!body.has("foodType") || !body.get("foodType").isJsonPrimitive()) {
                    sendError(exchange, 400, "Field 'foodType' is required and must be text.");
                    return;
                }
                String foodType = NetworkState.normalizeFoodType(body.get("foodType").getAsString());
                if (foodType.isEmpty()) {
                    sendError(exchange, 400, "Food type cannot be empty.");
                    return;
                }

                double qty = 0.0;
                if (body.has("totalQty") && body.get("totalQty").isJsonPrimitive()) {
                    qty = body.get("totalQty").getAsDouble();
                } else if (body.has("quantity") && body.get("quantity").isJsonPrimitive()) {
                    qty = body.get("quantity").getAsDouble();
                } else {
                    sendError(exchange, 400, "Quantity field 'quantity' is required and must be a number.");
                    return;
                }

                if (qty < NetworkState.MIN_FOOD_QTY) {
                    sendError(exchange, 400, "Quantity must be at least 2 kg.");
                    return;
                }

                if (!body.has("expiryMinutes") || !body.get("expiryMinutes").isJsonPrimitive()) {
                    sendError(exchange, 400, "Field 'expiryMinutes' is required and must be an integer.");
                    return;
                }
                int expiryMinutes = body.get("expiryMinutes").getAsInt();
                if (expiryMinutes <= 0) {
                    sendError(exchange, 400, "Expiry minutes must be greater than 0.");
                    return;
                }

                if (!body.has("readyToEat") || !body.get("readyToEat").isJsonPrimitive() || !body.get("readyToEat").getAsJsonPrimitive().isBoolean()) {
                    sendError(exchange, 400, "Field 'readyToEat' is required and must be a boolean (true or false).");
                    return;
                }
                boolean readyToEat = body.get("readyToEat").getAsBoolean();

                FoodDonation f = new FoodDonation();
                f.setDonationID(state.idGenerator.generateID("F"));
                f.setDonorID(donorID);
                f.setFoodType(foodType);
                f.setTotalQty(qty);
                f.setRemainingQty(qty);
                f.setExpiryTime(state.simulationClock.getNow() + expiryMinutes);
                f.setReadyToEat(readyToEat);
                f.setStatus(DonationStatus.AVAILABLE);

                if (!state.donationStore.insert(f.getDonationID(), f)) {
                    sendError(exchange, 400, "Failed to store food donation in database.");
                    return;
                }

                state.donationExpiryHeap.push(f.getExpiryTime(), f.getDonationID());

                if (state.autoMatchEnabled) {
                    allocationService.allocateDonationById(f.getDonationID());
                    allocationService.runWaitingQueuePass("new donation " + f.getDonationID() + " registered");
                    FoodDonation updatedF = state.donationStore.find(f.getDonationID());
                    if (updatedF != null) {
                        f = updatedF;
                    }
                }

                JsonObject result = new JsonObject();
                result.addProperty("donationID", f.getDonationID());
                result.addProperty("donorID", f.getDonorID());
                result.addProperty("foodType", f.getFoodType());
                result.addProperty("totalQty", f.getTotalQty());
                result.addProperty("remainingQty", f.getRemainingQty());
                result.addProperty("expiryTime", f.getExpiryTime());
                result.addProperty("expiryTimeFormatted", Clock.formatTime(f.getExpiryTime()));
                result.addProperty("readyToEat", f.isReadyToEat());
                result.addProperty("status", f.getStatus().toDisplayString());

                sendJson(exchange, 200, result);
            } catch (Exception e) {
                sendError(exchange, 400, "Validation error: " + e.getMessage());
            }
        }
    }

    // POST /api/allocate
    private void handlePostAllocate(HttpExchange exchange) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(200, -1);
            return;
        }
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendError(exchange, 405, "Method Not Allowed");
            return;
        }
        synchronized (state) {
            String requestedDonationID = "";
            String bodyStr = NetworkState.trim(readRequestBody(exchange));

            if (!bodyStr.isEmpty()) {
                JsonObject body;
                try {
                    body = JsonParser.parseString(bodyStr).getAsJsonObject();
                    if (body.has("donationID") && !body.get("donationID").isJsonNull()) {
                        if (!body.get("donationID").isJsonPrimitive() || !body.get("donationID").getAsJsonPrimitive().isString()) {
                            sendError(exchange, 400, "Field 'donationID' must be a string.");
                            return;
                        }
                        requestedDonationID = NetworkState.trim(body.get("donationID").getAsString());
                    }
                } catch (Exception e) {
                    sendError(exchange, 400, "Malformed JSON body.");
                    return;
                }
            }

            AllocationResult allocResult = requestedDonationID.isEmpty()
                    ? allocationService.allocateMostUrgentDonation()
                    : allocationService.allocateDonationById(requestedDonationID);

            JsonArray deliveriesJson = new JsonArray();
            for (CreatedDeliveryTrace d : allocResult.deliveriesCreated) {
                JsonObject obj = new JsonObject();
                obj.addProperty("deliveryID", d.deliveryID);
                obj.addProperty("donationID", d.donationID);
                obj.addProperty("receiverID", d.receiverID);
                obj.addProperty("receiverName", d.receiverName);
                obj.addProperty("volunteerID", d.volunteerID);
                obj.addProperty("qty", d.qty);
                obj.addProperty("pickupTime", d.pickupTime);
                obj.addProperty("pickupTimeFormatted", d.pickupTimeFormatted);
                obj.addProperty("completionTime", d.completionTime);
                obj.addProperty("completionTimeFormatted", d.completionTimeFormatted);
                deliveriesJson.add(obj);
            }

            JsonArray roundsJson = new JsonArray();
            for (AllocationRoundTrace r : allocResult.rounds) {
                JsonArray candidatesJson = new JsonArray();
                for (ReceiverCandidateTrace c : r.candidates) {
                    JsonObject cObj = new JsonObject();
                    cObj.addProperty("receiverID", c.receiverID);
                    cObj.addProperty("receiverName", c.receiverName);
                    cObj.addProperty("receiverType", c.receiverType);
                    cObj.addProperty("locationId", c.locationId);
                    cObj.addProperty("distanceKm", c.distanceKm);
                    cObj.addProperty("volunteerID", c.volunteerID);
                    cObj.addProperty("travelMinutes", c.travelMinutes);

                    JsonObject scoreObj = new JsonObject();
                    scoreObj.addProperty("priority", c.score.priorityScore);
                    scoreObj.addProperty("quantityFit", c.score.quantityFit);
                    scoreObj.addProperty("closeness", c.score.closenessScore);
                    scoreObj.addProperty("final", c.score.finalScore);
                    cObj.add("score", scoreObj);

                    candidatesJson.add(cObj);
                }

                JsonArray skippedJson = new JsonArray();
                for (SkippedReceiverTrace s : r.skipped) {
                    JsonObject sObj = new JsonObject();
                    sObj.addProperty("receiverID", s.receiverID);
                    sObj.addProperty("receiverName", s.receiverName);
                    sObj.addProperty("receiverType", s.receiverType);
                    sObj.addProperty("reason", s.reason);
                    skippedJson.add(sObj);
                }

                JsonElement deliveryObj = JsonNull.INSTANCE;
                if (r.delivery != null && r.delivery.created) {
                    JsonObject dObj = new JsonObject();
                    dObj.addProperty("deliveryID", r.delivery.deliveryID);
                    dObj.addProperty("donationID", r.delivery.donationID);
                    dObj.addProperty("receiverID", r.delivery.receiverID);
                    dObj.addProperty("receiverName", r.delivery.receiverName);
                    dObj.addProperty("volunteerID", r.delivery.volunteerID);
                    dObj.addProperty("qty", r.delivery.qty);
                    dObj.addProperty("pickupTime", r.delivery.pickupTime);
                    dObj.addProperty("pickupTimeFormatted", r.delivery.pickupTimeFormatted);
                    dObj.addProperty("completionTime", r.delivery.completionTime);
                    dObj.addProperty("completionTimeFormatted", r.delivery.completionTimeFormatted);
                    deliveryObj = dObj;
                }

                JsonObject rObj = new JsonObject();
                rObj.addProperty("round", r.roundNumber);
                rObj.addProperty("remainingDonationQty", r.remainingDonationQty);
                rObj.add("candidates", candidatesJson);
                rObj.add("skipped", skippedJson);
                rObj.addProperty("selectedReceiverID", r.selectedReceiverID);
                rObj.addProperty("selectedReceiverName", r.selectedReceiverName);
                rObj.addProperty("selectedScore", r.selectedScore);
                rObj.addProperty("winnerReceiverID", r.selectedReceiverID);
                rObj.addProperty("winnerReceiverName", r.selectedReceiverName);
                rObj.addProperty("winnerScore", r.selectedScore);
                rObj.add("delivery", deliveryObj);
                rObj.addProperty("note", r.note);

                roundsJson.add(rObj);
            }

            JsonObject resp = new JsonObject();
            resp.addProperty("success", true);
            resp.addProperty("eligible", allocResult.eligible);
            resp.addProperty("message", allocResult.message);
            resp.addProperty("donationID", allocResult.donationID);
            resp.addProperty("donorID", allocResult.donorID);
            resp.addProperty("foodType", allocResult.foodType);
            resp.addProperty("initialQty", allocResult.initialQty);
            resp.addProperty("leftoverKg", allocResult.leftoverQty);
            resp.addProperty("status", allocResult.status);
            resp.add("deliveriesCreated", deliveriesJson);
            resp.add("rounds", roundsJson);

            sendJson(exchange, 200, resp);
        }
    }

    // GET /api/distance?from=L001&to=L003
    private void handleGetDistance(HttpExchange exchange) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(200, -1);
            return;
        }
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendError(exchange, 405, "Method Not Allowed");
            return;
        }
        synchronized (state) {
            Map<String, String> params = parseQueryParams(exchange.getRequestURI());
            if (!params.containsKey("from") || !params.containsKey("to")) {
                sendError(exchange, 400, "Query parameters 'from' and 'to' are required.");
                return;
            }

            String from = NetworkState.trim(params.get("from"));
            String to = NetworkState.trim(params.get("to"));

            if (!NetworkState.validLocation(from) || !NetworkState.validLocation(to)) {
                sendError(exchange, 400, "Both 'from' and 'to' must be valid locations (L001-L010).");
                return;
            }

            LocationGraph.PathResult pathResult = state.locationGraph.shortestPath(from, to);
            if (pathResult.distance < 0) {
                sendError(exchange, 400, "No route found between " + from + " and " + to + ".");
                return;
            }

            int travelMinutes = FeasibilityService.calculateTravelTime(pathResult.distance);

            JsonObject resp = new JsonObject();
            resp.addProperty("from", from);
            resp.addProperty("to", to);
            resp.addProperty("distance", pathResult.distance);
            resp.addProperty("travelMinutes", travelMinutes);

            JsonArray pathArr = new JsonArray();
            for (String p : pathResult.path) pathArr.add(p);
            resp.add("path", pathArr);

            sendJson(exchange, 200, resp);
        }
    }

    // GET /api/graph
    private void handleGetGraph(HttpExchange exchange) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(200, -1);
            return;
        }
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendError(exchange, 405, "Method Not Allowed");
            return;
        }
        synchronized (state) {
            List<String> nodes = state.locationGraph.getNodes();
            List<LocationGraph.GraphEdge> edges = state.locationGraph.getUndirectedEdges();

            JsonArray nodesJson = new JsonArray();
            for (String node : nodes) nodesJson.add(node);

            JsonArray edgesJson = new JsonArray();
            for (LocationGraph.GraphEdge e : edges) {
                JsonObject eObj = new JsonObject();
                eObj.addProperty("from", e.from);
                eObj.addProperty("to", e.to);
                eObj.addProperty("distance", e.distance);
                edgesJson.add(eObj);
            }

            JsonObject resp = new JsonObject();
            resp.add("nodes", nodesJson);
            resp.add("edges", edgesJson);

            sendJson(exchange, 200, resp);
        }
    }

    // GET /api/inspector
    private void handleGetInspector(HttpExchange exchange) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(200, -1);
            return;
        }
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendError(exchange, 405, "Method Not Allowed");
            return;
        }
        synchronized (state) {
            // 1. Expiry Min-Heap
            JsonArray expiryHeapJson = new JsonArray();
            List<DonationExpiryMinHeap.DonationHeapNode> expiryNodes = state.donationExpiryHeap.toVector();
            for (int i = 0; i < expiryNodes.size(); i++) {
                DonationExpiryMinHeap.DonationHeapNode node = expiryNodes.get(i);
                FoodDonation don = state.donationStore.find(node.donationID);
                String donStatus = don != null ? don.getStatus().toDisplayString() : "UNKNOWN";

                JsonObject obj = new JsonObject();
                obj.addProperty("index", i);
                obj.addProperty("expiryTime", node.expiryTime);
                obj.addProperty("expiryFormatted", Clock.formatTime(node.expiryTime));
                obj.addProperty("donationID", node.donationID);
                obj.addProperty("insertionOrder", node.insertionOrder);
                obj.addProperty("donationStatus", donStatus);
                expiryHeapJson.add(obj);
            }

            // 2. Event Min-Heap
            JsonArray eventHeapJson = new JsonArray();
            List<EventMinHeap.SimulationEvent> eventNodes = state.eventHeap.toVector();
            for (int i = 0; i < eventNodes.size(); i++) {
                EventMinHeap.SimulationEvent ev = eventNodes.get(i);
                String evType = (ev.eventType == EventMinHeap.EventType.PICKUP_EVENT) ? "PICKUP" : "DELIVERY";

                JsonObject obj = new JsonObject();
                obj.addProperty("index", i);
                obj.addProperty("time", ev.eventTime);
                obj.addProperty("timeFormatted", Clock.formatTime(ev.eventTime));
                obj.addProperty("deliveryID", ev.deliveryID);
                obj.addProperty("type", evType);
                obj.addProperty("insertionOrder", ev.insertionOrder);
                eventHeapJson.add(obj);
            }

            // 3. RecordStores
            JsonObject recordStoresJson = new JsonObject();
            recordStoresJson.add("donors", serializeBuckets(state.donorStore));
            recordStoresJson.add("receivers", serializeBuckets(state.receiverStore));
            recordStoresJson.add("volunteers", serializeBuckets(state.volunteerStore));
            recordStoresJson.add("donations", serializeBuckets(state.donationStore));
            recordStoresJson.add("deliveries", serializeBuckets(state.deliveryStore));

            // 4. Graph
            JsonObject graphJson = new JsonObject();
            List<String> sortedNodes = state.locationGraph.getNodes();
            Map<String, List<LocationGraph.Edge>> adj = state.locationGraph.getAdjacencyList();
            for (String nodeId : sortedNodes) {
                JsonArray neighborsJson = new JsonArray();
                List<LocationGraph.Edge> edgeList = adj.get(nodeId);
                if (edgeList != null) {
                    for (LocationGraph.Edge edge : edgeList) {
                        JsonObject obj = new JsonObject();
                        obj.addProperty("to", edge.to);
                        obj.addProperty("distance", edge.distance);
                        neighborsJson.add(obj);
                    }
                }
                graphJson.add(nodeId, neighborsJson);
            }

            // 5. Waiting Queue
            JsonArray waitingQueueJson = new JsonArray();
            List<String> queueIds = state.waitingQueue.toVector();
            for (int i = 0; i < queueIds.size(); i++) {
                FoodDonation d = state.donationStore.find(queueIds.get(i));
                String dStatus = d != null ? d.getStatus().toDisplayString() : "UNKNOWN";
                String dFood = d != null ? d.getFoodType() : "";
                double dRem = d != null ? d.getRemainingQty() : 0.0;
                String dExp = d != null ? Clock.formatTime(d.getExpiryTime()) : "";
                boolean isStale = (d == null ||
                        d.getStatus() == DonationStatus.EXPIRED ||
                        d.getStatus() == DonationStatus.FULLY_ALLOCATED ||
                        d.getExpiryTime() <= state.simulationClock.getNow() ||
                        d.getRemainingQty() <= 0.000001);

                JsonObject obj = new JsonObject();
                obj.addProperty("index", i);
                obj.addProperty("donationID", queueIds.get(i));
                obj.addProperty("foodType", dFood);
                obj.addProperty("remainingQty", dRem);
                obj.addProperty("expiryFormatted", dExp);
                obj.addProperty("status", dStatus);
                obj.addProperty("isStale", isStale);
                waitingQueueJson.add(obj);
            }

            JsonObject response = new JsonObject();
            response.add("expiryHeap", expiryHeapJson);
            response.add("eventHeap", eventHeapJson);
            response.add("recordStores", recordStoresJson);
            response.add("graph", graphJson);
            response.add("waitingQueue", waitingQueueJson);

            sendJson(exchange, 200, response);
        }
    }

    private <T> JsonObject serializeBuckets(RecordStore<T> store) {
        RecordStore.BucketInfo info = store.bucketInfo();
        JsonArray bucketsJson = new JsonArray();
        for (RecordStore.BucketEntry b : info.buckets) {
            JsonObject bObj = new JsonObject();
            bObj.addProperty("index", b.index);
            bObj.addProperty("chainLength", b.chainLength);
            JsonArray keysArr = new JsonArray();
            for (String k : b.keys) keysArr.add(k);
            bObj.add("keys", keysArr);
            bucketsJson.add(bObj);
        }
        JsonObject res = new JsonObject();
        res.addProperty("size", info.size);
        res.addProperty("bucketCount", info.bucketCount);
        res.addProperty("loadFactor", info.loadFactor);
        res.add("buckets", bucketsJson);
        return res;
    }

    // POST /api/settings
    private void handlePostSettings(HttpExchange exchange) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(200, -1);
            return;
        }
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendError(exchange, 405, "Method Not Allowed");
            return;
        }
        synchronized (state) {
            String bodyStr = readRequestBody(exchange);
            JsonObject body;
            try {
                body = JsonParser.parseString(bodyStr).getAsJsonObject();
            } catch (Exception e) {
                sendError(exchange, 400, "Malformed JSON body.");
                return;
            }

            if (!body.has("autoMatch") || !body.get("autoMatch").isJsonPrimitive() || !body.get("autoMatch").getAsJsonPrimitive().isBoolean()) {
                sendError(exchange, 400, "Field 'autoMatch' must be a boolean.");
                return;
            }

            boolean autoMatch = body.get("autoMatch").getAsBoolean();
            state.autoMatchEnabled = autoMatch;

            JsonObject settingsObj = new JsonObject();
            settingsObj.addProperty("autoMatch", state.autoMatchEnabled);

            JsonObject resp = new JsonObject();
            resp.addProperty("success", true);
            resp.add("settings", settingsObj);

            sendJson(exchange, 200, resp);
        }
    }

    // POST /api/retry-waiting
    private void handlePostRetryWaiting(HttpExchange exchange) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(200, -1);
            return;
        }
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendError(exchange, 405, "Method Not Allowed");
            return;
        }
        synchronized (state) {
            WaitingPassResult pass = allocationService.runWaitingQueuePass("manual retry button");

            JsonArray deliveriesJson = new JsonArray();
            for (CreatedDeliveryTrace d : pass.deliveriesCreated) {
                JsonObject obj = new JsonObject();
                obj.addProperty("deliveryID", d.deliveryID);
                obj.addProperty("donationID", d.donationID);
                obj.addProperty("receiverID", d.receiverID);
                obj.addProperty("receiverName", d.receiverName);
                obj.addProperty("volunteerID", d.volunteerID);
                obj.addProperty("qty", d.qty);
                obj.addProperty("pickupTime", d.pickupTime);
                obj.addProperty("pickupTimeFormatted", d.pickupTimeFormatted);
                obj.addProperty("completionTime", d.completionTime);
                obj.addProperty("completionTimeFormatted", d.completionTimeFormatted);
                deliveriesJson.add(obj);
            }

            String msg = "Checked " + pass.checkedCount + " waiting donation(s); created " +
                    pass.deliveriesCreated.size() + " delivery(s).";

            JsonObject resp = new JsonObject();
            resp.addProperty("success", true);
            resp.addProperty("checkedCount", pass.checkedCount);
            resp.addProperty("droppedCount", pass.droppedCount);
            resp.addProperty("queueSize", state.waitingQueue.size());
            resp.add("deliveriesCreated", deliveriesJson);
            resp.addProperty("message", msg);

            sendJson(exchange, 200, resp);
        }
    }

    // POST /api/emergency-requests (Synopsis Flowchart box 5)
    private void handlePostEmergencyRequests(HttpExchange exchange) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(200, -1);
            return;
        }
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendError(exchange, 405, "Method Not Allowed");
            return;
        }
        synchronized (state) {
            String bodyStr = readRequestBody(exchange);
            JsonObject body;
            try {
                body = JsonParser.parseString(bodyStr).getAsJsonObject();
            } catch (Exception e) {
                sendError(exchange, 400, "Malformed JSON body.");
                return;
            }

            // Force priority to 3 (EMERGENCY)
            body.addProperty("needPriority", 3);
            if (!body.has("receiverType") && !body.has("type")) {
                body.addProperty("receiverType", "NGO");
            }

            // Reuse receiver handler logic by wrapping exchange or dispatching
            // Create receiver directly:
            try {
                String type = body.has("receiverType") ? body.get("receiverType").getAsString() : "NGO";
                String name = body.get("name").getAsString();
                String phone = body.get("phone").getAsString();
                String loc = body.has("locationId") ? body.get("locationId").getAsString() : body.get("location").getAsString();
                String foodType = NetworkState.normalizeFoodType(body.get("foodType").getAsString());
                double qty = body.has("requiredQty") ? body.get("requiredQty").getAsDouble() : body.get("quantity").getAsDouble();

                String id = state.idGenerator.generateID("R");
                Receiver receiver;
                if ("Community Kitchen".equals(type)) {
                    receiver = new CommunityKitchen(id, name, phone, loc, foodType, qty, NeedPriority.EMERGENCY);
                } else if ("Street Spot".equals(type)) {
                    receiver = new StreetSpot(id, name, phone, loc, foodType, qty, NeedPriority.EMERGENCY);
                } else {
                    receiver = new NGO(id, name, phone, loc, foodType, qty, NeedPriority.EMERGENCY);
                }

                state.receiverStore.insert(receiver.getReceiverID(), receiver);
                state.logEvent("Emergency Request registered for " + receiver.getName() + " (" + NetworkState.formatKg(qty) + " kg " + foodType + ").");

                if (state.autoMatchEnabled) {
                    allocationService.runWaitingQueuePass("emergency request " + receiver.getReceiverID());
                }

                JsonObject result = new JsonObject();
                result.addProperty("success", true);
                result.addProperty("receiverID", receiver.getReceiverID());
                result.addProperty("message", "Emergency request registered successfully with highest priority.");
                sendJson(exchange, 200, result);
            } catch (Exception e) {
                sendError(exchange, 400, "Validation error: " + e.getMessage());
            }
        }
    }
}
