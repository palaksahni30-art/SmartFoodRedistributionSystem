package com.smartfood.models;

public class StreetSpot extends Receiver {

    public StreetSpot() {
        super();
    }

    public StreetSpot(String id, String name, String phone, String locationId,
                      String foodType, double requiredQty, NeedPriority priority) {
        super(id, name, phone, locationId, foodType, requiredQty, priority);
    }

    @Override
    public String getReceiverType() {
        return "Street Spot";
    }

    @Override
    public boolean canAccept(String food, double quantity, boolean readyToEat) {
        if (food == null) return false;
        return food.trim().equalsIgnoreCase(getFoodType()) &&
               quantity > 0 &&
               getRemainingNeedQty() > 0 &&
               readyToEat;
    }
}
