package com.smartfood.models;

public class SkippedReceiverTrace {
    public String receiverID;
    public String receiverName;
    public String receiverType;
    public String reason;

    public SkippedReceiverTrace(String receiverID, String receiverName, String receiverType, String reason) {
        this.receiverID = receiverID;
        this.receiverName = receiverName;
        this.receiverType = receiverType;
        this.reason = reason;
    }
}
