package com.smartfood.models;

import java.util.ArrayList;
import java.util.List;

public class AllocationResult {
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

    public AllocationResult() {
    }
}
