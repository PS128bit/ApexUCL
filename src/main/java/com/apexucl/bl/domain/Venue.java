package com.apexucl.bl.domain;

/** A stadium where fixtures are played. */
public class Venue {

    private final String venueId;
    private final String stadiumName;
    private final String city;
    private final int capacity;

    public Venue(String venueId, String stadiumName, String city, int capacity) {
        if (stadiumName == null || stadiumName.isBlank()) {
            throw new IllegalArgumentException("Stadium name is required.");
        }
        if (capacity <= 0) {
            throw new IllegalArgumentException("Capacity must be a positive number.");
        }
        this.venueId = venueId;
        this.stadiumName = stadiumName.trim();
        this.city = city == null ? "" : city.trim();
        this.capacity = capacity;
    }

    public String getVenueId() { return venueId; }
    public String getStadiumName() { return stadiumName; }
    public String getCity() { return city; }
    public int getCapacity() { return capacity; }

    @Override
    public String toString() {
        return stadiumName + (city.isEmpty() ? "" : " (" + city + ")");
    }
}
