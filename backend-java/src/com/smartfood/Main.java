package com.smartfood;

import com.smartfood.server.ApiServer;
import com.smartfood.services.*;

import java.io.File;
import java.io.IOException;

public class Main {

    public static void main(String[] args) {
        int port = 8080;
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException ignored) {
            }
        }

        // Locate web directory containing frontend files
        File webDir = findWebDirectory();
        if (webDir == null || !webDir.exists()) {
            System.err.println("Warning: 'web' directory not found! Static frontend serving may fail.");
            webDir = new File("web");
        }

        // Initialize domain state
        NetworkState state = new NetworkState();
        state.seedDemoData();

        FeasibilityService feasibilityService = new FeasibilityService(state);
        AllocationService allocationService = new AllocationService(state, feasibilityService);
        SimulationService simulationService = new SimulationService(state, allocationService);

        ApiServer server = new ApiServer(
                port,
                state,
                feasibilityService,
                allocationService,
                simulationService,
                webDir
        );

        try {
            server.start();
        } catch (IOException e) {
            System.err.println("Fatal: Failed to start HTTP server on port " + port + ": " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }

    private static File findWebDirectory() {
        File[] candidates = new File[]{
                new File("web"),
                new File("../web"),
                new File("c:/Users/neeti/Downloads/JAVA PBL/SmartFoodRedistribution - Copy/SmartFoodRedistribution - Copy/web")
        };
        for (File candidate : candidates) {
            if (candidate.exists() && candidate.isDirectory() && new File(candidate, "index.html").exists()) {
                try {
                    return candidate.getCanonicalFile();
                } catch (IOException e) {
                    return candidate;
                }
            }
        }
        return candidates[0];
    }
}
