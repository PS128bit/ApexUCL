package com.apexucl.bl.domain;

import java.time.LocalDate;

/** A yellow or red card shown to a player in a fixture (UC-09). */
public class DisciplinaryRecord {

    private final String recordId;
    private final CardType cardType;
    private final int minute;
    private final LocalDate issuedOn;
    private final Fixture fixture;
    private final Player player;

    public DisciplinaryRecord(String recordId, CardType cardType, int minute,
                              LocalDate issuedOn, Fixture fixture, Player player) {
        this.recordId = recordId;
        this.cardType = cardType;
        this.minute = minute;
        this.issuedOn = issuedOn;
        this.fixture = fixture;
        this.player = player;
    }

    public String getRecordId() { return recordId; }
    public CardType getCardType() { return cardType; }
    public int getMinute() { return minute; }
    public LocalDate getIssuedOn() { return issuedOn; }
    public Fixture getFixture() { return fixture; }
    public Player getPlayer() { return player; }
}
