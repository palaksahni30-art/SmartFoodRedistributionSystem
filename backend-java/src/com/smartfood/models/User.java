package com.smartfood.models;

public abstract class User {
    private String id;
    private String name;
    private String phone;
    private String locationId;

    public User() {
    }

    public User(String id, String name, String phone, String locationId) {
        setId(id);
        setName(name);
        setPhone(phone);
        setLocationId(locationId);
    }

    public abstract String getUserType();

    public String getId() {
        return id;
    }

    public void setId(String id) {
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalArgumentException("User ID cannot be empty.");
        }
        this.id = id.trim();
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("User name cannot be empty.");
        }
        this.name = name.trim();
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        if (phone == null || phone.trim().isEmpty()) {
            throw new IllegalArgumentException("Phone number cannot be empty.");
        }
        this.phone = phone.trim();
    }

    public String getLocationId() {
        return locationId;
    }

    public void setLocationId(String locationId) {
        if (locationId == null || locationId.trim().isEmpty()) {
            throw new IllegalArgumentException("Location cannot be empty.");
        }
        this.locationId = locationId.trim();
    }

    @Override
    public String toString() {
        return String.format("%s[id=%s, name=%s, location=%s]", getUserType(), id, name, locationId);
    }
}
