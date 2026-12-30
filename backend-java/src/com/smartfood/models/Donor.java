package com.smartfood.models;

public class Donor extends User {

    public Donor() {
        super();
    }

    public Donor(String donorID, String name, String phone, String locationId) {
        super(donorID, name, phone, locationId);
    }

    public String getDonorID() {
        return getId();
    }

    public void setDonorID(String donorID) {
        setId(donorID);
    }

    @Override
    public String getUserType() {
        return "Donor";
    }
}
