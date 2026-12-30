package com.smartfood.models;

import com.smartfood.interfaces.Matchable;

public abstract class Receiver extends User implements Matchable {
    private String foodType;
    private double requiredQty;
    private double remainingNeedQty;
    private NeedPriority needPriority;

    public Receiver() {
        super();
        this.needPriority = NeedPriority.NORMAL;
    }

    public Receiver(String id, String name, String phone, String locationId,
                    String foodType, double requiredQty, NeedPriority priority) {
        super(id, name, phone, locationId);
        setFoodType(foodType);
        setRequiredQty(requiredQty);
        this.remainingNeedQty = requiredQty;
        setNeedPriority(priority);
    }

    public abstract String getReceiverType();

    @Override
    public abstract boolean canAccept(String food, double quantity, boolean readyToEat);

    public String getReceiverID() {
        return getId();
    }

    public void setReceiverID(String receiverID) {
        setId(receiverID);
    }

    public String getFoodType() {
        return foodType;
    }

    public void setFoodType(String foodType) {
        if (foodType == null || foodType.trim().isEmpty()) {
            throw new IllegalArgumentException("Food type cannot be empty.");
        }
        this.foodType = foodType.trim().toLowerCase();
    }

    public double getRequiredQty() {
        return requiredQty;
    }

    public void setRequiredQty(double requiredQty) {
        if (requiredQty <= 0) {
            throw new IllegalArgumentException("Required quantity must be positive.");
        }
        this.requiredQty = requiredQty;
    }

    public double getRemainingNeedQty() {
        return remainingNeedQty;
    }

    public void setRemainingNeedQty(double remainingNeedQty) {
        this.remainingNeedQty = Math.max(0.0, remainingNeedQty);
    }

    public void fulfillNeed(double qty) {
        this.remainingNeedQty = Math.max(0.0, this.remainingNeedQty - qty);
    }

    public NeedPriority getNeedPriority() {
        return needPriority;
    }

    public void setNeedPriority(NeedPriority needPriority) {
        this.needPriority = needPriority != null ? needPriority : NeedPriority.NORMAL;
    }

    @Override
    public String getUserType() {
        return "Receiver";
    }

    @Override
    public double getRemainingNeed() {
        return remainingNeedQty;
    }

    @Override
    public String getTargetFoodType() {
        return foodType;
    }
}
