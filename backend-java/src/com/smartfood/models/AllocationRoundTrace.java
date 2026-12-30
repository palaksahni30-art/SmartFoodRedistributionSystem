package com.smartfood.models;

import java.util.ArrayList;
import java.util.List;

public class AllocationRoundTrace {
    public int roundNumber = 0;
    public double remainingDonationQty = 0.0;
    public List<ReceiverCandidateTrace> candidates = new ArrayList<>();
    public List<SkippedReceiverTrace> skipped = new ArrayList<>();
    public String selectedReceiverID = "";
    public String selectedReceiverName = "";
    public double selectedScore = 0.0;
    public String winnerReceiverID = "";
    public String winnerReceiverName = "";
    public double winnerScore = 0.0;
    public CreatedDeliveryTrace delivery = new CreatedDeliveryTrace();
    public String note = "";

    public AllocationRoundTrace() {
    }
}
