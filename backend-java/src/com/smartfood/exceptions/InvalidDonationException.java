package com.smartfood.exceptions;

public class InvalidDonationException extends ValidationException {
    public InvalidDonationException(String message) {
        super(message);
    }
}
