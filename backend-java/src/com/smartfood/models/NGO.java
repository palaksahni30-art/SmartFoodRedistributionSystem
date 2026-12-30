package com.smartfood.models;

public class NGO extends Receiver {

    public NGO() {
        super();
    }

    public NGO(String id, String name, String phone, String locationId,
               String foodType, double requiredQty, NeedPriority priority) {
        super(id, name, phone, locationId, foodType, requiredQty, priority);
    }

    @Override
    public String getReceiverType() {
        return "NGO";
    }

    @Override
    public boolean canAccept(String food, double quantity, boolean readyToEat) {
        if (food == null) return false;
        return food.trim().equalsIgnoreCase(getFoodType()) &&
               quantity > 0 &&
               getRemainingNeedQty() > 0;
    }
}
