package com.smartfood.interfaces;

public interface Matchable {
    boolean canAccept(String foodType, double quantity, boolean readyToEat);
    double getRemainingNeed();
    String getTargetFoodType();
}
