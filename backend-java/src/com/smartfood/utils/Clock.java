package com.smartfood.utils;

public class Clock {
    private int now;
    private final int startHour;
    private final int startMinute;

    public Clock() {
        this.now = 0;
        this.startHour = 14;
        this.startMinute = 0;
    }

    public synchronized int getNow() {
        return now;
    }

    public synchronized boolean advanceBy(int minutes) {
        if (minutes <= 0) {
            return false;
        }
        this.now += minutes;
        return true;
    }

    public synchronized void reset() {
        this.now = 0;
    }

    public static String formatTime(int minutes) {
        int totalMinutes = 14 * 60 + 0 + minutes;
        int day = totalMinutes / 1440 + 1;
        int hour = (totalMinutes / 60) % 24;
        int minute = totalMinutes % 60;
        return String.format("Day %d, %02d:%02d", day, hour, minute);
    }

    public synchronized String getFormattedTime() {
        return formatTime(this.now);
    }
}
