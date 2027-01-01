package com.apexucl.bl.domain;

/** A key event inside a match, e.g. a goal at 37' (UC-07). */
public class MatchEvent {

    private final int minute;
    private final EventType eventType;
    private final String description;
    private final Player player;       // 0..1
    private final Club creditedClub;   // side the event counts for

    public MatchEvent(int minute, EventType eventType, String description, Player player, Club creditedClub) {
        this.minute = minute;
        this.eventType = eventType;
        this.description = description;
        this.player = player;
        this.creditedClub = creditedClub;
    }

    public int getMinute() { return minute; }
    public EventType getEventType() { return eventType; }
    public String getDescription() { return description; }
    public Player getPlayer() { return player; }
    public Club getCreditedClub() { return creditedClub; }

    @Override
    public String toString() {
        return minute + "'  " + description;
    }
}
