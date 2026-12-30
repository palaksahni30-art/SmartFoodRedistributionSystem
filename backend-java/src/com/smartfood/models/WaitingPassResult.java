package com.smartfood.models;

import java.util.ArrayList;
import java.util.List;

public class WaitingPassResult {
    public int checkedCount = 0;
    public int droppedCount = 0;
    public List<CreatedDeliveryTrace> deliveriesCreated = new ArrayList<>();

    public WaitingPassResult() {
    }
}
