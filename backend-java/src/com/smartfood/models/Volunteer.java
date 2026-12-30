package com.smartfood.models;

import com.smartfood.interfaces.Trackable;

public class Volunteer extends User implements Trackable {
    private int freeAt;

    public Volunteer() {
        super();
        this.freeAt = 0;
    }

    public Volunteer(String volunteerID, String name, String phone, String currentLocation) {
        this(volunteerID, name, phone, currentLocation, 0);
    }

    public Volunteer(String volunteerID, String name, String phone, String currentLocation, int freeAt) {
        super(volunteerID, name, phone, currentLocation);
        this.freeAt = Math.max(0, freeAt);
    }

    public String getVolunteerID() {
        return getId();
    }

    public void setVolunteerID(String volunteerID) {
        setId(volunteerID);
    }

    public String getCurrentLocation() {
        return getLocationId();
    }

    public void setCurrentLocation(String currentLocation) {
        setLocationId(currentLocation);
    }

    public int getFreeAt() {
        return freeAt;
    }

    public void setFreeAt(int freeAt) {
        this.freeAt = Math.max(0, freeAt);
    }

    public boolean isAvailable(int currentTime) {
        return freeAt <= currentTime;
    }

    @Override
    public String getUserType() {
        return "Volunteer";
    }

    @Override
    public String getTrackingID() {
        return getId();
    }

    @Override
    public String getStatusString() {
        return freeAt == 0 ? "AVAILABLE" : ("BUSY_UNTIL_" + freeAt);
    }

    @Override
    public String getCurrentLocationId() {
        return getLocationId();
    }
}
