package com.apexucl.bl.domain;

/**
 * The three official qualification zones of the 36-team table (D5 enumeration).
 * Each tier knows its own rank range and its text badge (UC-10 extension 2a).
 */
public enum QualificationTier {
    DIRECT_R16(1, 8, "R16 Bye"),
    KNOCKOUT_PLAYOFF(9, 24, "Play-off"),
    ELIMINATED(25, 36, "Eliminated");

    private final int fromRank;
    private final int toRank;
    private final String badge;

    QualificationTier(int fromRank, int toRank, String badge) {
        this.fromRank = fromRank;
        this.toRank = toRank;
        this.badge = badge;
    }

    public int getFromRank() { return fromRank; }
    public int getToRank() { return toRank; }
    public String getBadge() { return badge; }

    /** Returns the tier a final league rank belongs to (boundaries 8/9 and 24/25). */
    public static QualificationTier forRank(int rank) {
        for (QualificationTier tier : values()) {
            if (rank >= tier.fromRank && rank <= tier.toRank) {
                return tier;
            }
        }
        throw new IllegalArgumentException("Rank must be between 1 and 36: " + rank);
    }
}
