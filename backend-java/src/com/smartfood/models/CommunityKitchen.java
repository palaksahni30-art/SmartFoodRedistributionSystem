package com.smartfood.models;

public class CommunityKitchen extends Receiver {

    public CommunityKitchen() {
        super();
    }

    public CommunityKitchen(String id, String name, String phone, String locationId,
                            String foodType, double requiredQty, NeedPriority priority) {
        super(id, name, phone, locationId, foodType, requiredQty, priority);
    }

    @Override
    public String getReceiverType() {
        return "Community Kitchen";
    }

    @Override
    public boolean canAccept(String food, double quantity, boolean readyToEat) {
        if (food == null) return false;
        return food.trim().equalsIgnoreCase(getFoodType()) &&
               quantity > 0 &&
               getRemainingNeedQty() > 0;
    }
}
