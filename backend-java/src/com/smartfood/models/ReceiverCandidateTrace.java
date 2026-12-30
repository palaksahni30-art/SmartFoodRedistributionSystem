package com.smartfood.models;

public class ReceiverCandidateTrace {
    public String receiverID;
    public String receiverName;
    public String receiverType;
    public String locationId;
    public double distanceKm;
    public String volunteerID;
    public int travelMinutes;
    public ScoreBreakdown score;

    public ReceiverCandidateTrace(String receiverID, String receiverName, String receiverType,
                                  String locationId, double distanceKm, String volunteerID,
                                  int travelMinutes, ScoreBreakdown score) {
        this.receiverID = receiverID;
        this.receiverName = receiverName;
        this.receiverType = receiverType;
        this.locationId = locationId;
        this.distanceKm = distanceKm;
        this.volunteerID = volunteerID;
        this.travelMinutes = travelMinutes;
        this.score = score;
    }
}
