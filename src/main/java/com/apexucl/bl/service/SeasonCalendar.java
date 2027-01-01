package com.apexucl.bl.service;

import com.apexucl.bl.domain.KnockoutStage;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure Fabrication holding the 2025/26 UEFA match calendar: the league phase
 * matchday windows and the knockout leg dates. Kick-offs are 18:45 and 21:00 CET.
 */
public class SeasonCalendar {

    public static final LocalTime EARLY_KICK_OFF = LocalTime.of(18, 45);
    public static final LocalTime LATE_KICK_OFF = LocalTime.of(21, 0);
    public static final LocalTime FINAL_KICK_OFF = LocalTime.of(18, 0);
    public static final int MATCHES_PER_MATCHDAY = 18;

    /** League phase match days of 2025/26 (matchday 1 ran over three days, matchday 8 over one). */
    private static final LocalDate[][] LEAGUE_DAYS = {
            {LocalDate.of(2025, 9, 16), LocalDate.of(2025, 9, 17), LocalDate.of(2025, 9, 18)},
            {LocalDate.of(2025, 9, 30), LocalDate.of(2025, 10, 1)},
            {LocalDate.of(2025, 10, 21), LocalDate.of(2025, 10, 22)},
            {LocalDate.of(2025, 11, 4), LocalDate.of(2025, 11, 5)},
            {LocalDate.of(2025, 11, 25), LocalDate.of(2025, 11, 26)},
            {LocalDate.of(2025, 12, 9), LocalDate.of(2025, 12, 10)},
            {LocalDate.of(2026, 1, 20), LocalDate.of(2026, 1, 21)},
            {LocalDate.of(2026, 1, 28)},
    };

    /** First-leg Tuesday/Wednesday and second-leg Tuesday/Wednesday of each two-legged round. */
    private static LocalDate[] roundDays(KnockoutStage stage) {
        return switch (stage) {
            case PLAYOFF -> new LocalDate[]{LocalDate.of(2026, 2, 17), LocalDate.of(2026, 2, 18),
                    LocalDate.of(2026, 2, 24), LocalDate.of(2026, 2, 25)};
            case R16 -> new LocalDate[]{LocalDate.of(2026, 3, 10), LocalDate.of(2026, 3, 11),
                    LocalDate.of(2026, 3, 17), LocalDate.of(2026, 3, 18)};
            case QF -> new LocalDate[]{LocalDate.of(2026, 4, 7), LocalDate.of(2026, 4, 8),
                    LocalDate.of(2026, 4, 14), LocalDate.of(2026, 4, 15)};
            case SF -> new LocalDate[]{LocalDate.of(2026, 4, 28), LocalDate.of(2026, 4, 29),
                    LocalDate.of(2026, 5, 5), LocalDate.of(2026, 5, 6)};
            case FINAL -> new LocalDate[]{LocalDate.of(2026, 5, 30)};
        };
    }

    private static int tiesInRound(KnockoutStage stage) {
        return switch (stage) {
            case PLAYOFF, R16 -> 8;
            case QF -> 4;
            case SF -> 2;
            case FINAL -> 1;
        };
    }

    /** The 18 kick-off slots of a league matchday: two 18:45 games per day, the rest at 21:00. */
    public List<LocalDateTime> leagueKickOffs(int matchday) {
        if (matchday < 1 || matchday > LEAGUE_DAYS.length) {
            throw new IllegalArgumentException("Matchday must be 1 to " + LEAGUE_DAYS.length + ".");
        }
        LocalDate[] days = LEAGUE_DAYS[matchday - 1];
        List<LocalDateTime> slots = new ArrayList<>();
        int perDay = MATCHES_PER_MATCHDAY / days.length;
        for (LocalDate day : days) {
            for (int i = 0; i < perDay; i++) {
                boolean early = days.length > 1 && i < 2;
                slots.add(LocalDateTime.of(day, early ? EARLY_KICK_OFF : LATE_KICK_OFF));
            }
        }
        return slots;
    }

    public List<LocalDate> leagueDays(int matchday) {
        return List.of(LEAGUE_DAYS[matchday - 1]);
    }

    /** Kick-offs of each leg of the n-th tie of a round (half the ties play on each day). */
    public List<LocalDateTime> knockoutKickOffs(KnockoutStage stage, int tieNumber) {
        LocalDate[] days = roundDays(stage);
        if (stage == KnockoutStage.FINAL) {
            return List.of(LocalDateTime.of(days[0], FINAL_KICK_OFF));
        }
        int half = Math.max(1, tiesInRound(stage) / 2);
        int dayIndex = ((tieNumber - 1) / half) % 2;     // first half on Tuesday, second half on Wednesday
        boolean early = stage == KnockoutStage.PLAYOFF || stage == KnockoutStage.R16
                ? (tieNumber - 1) % half == 0 : false;   // one early game per night in the bigger rounds
        LocalTime time = early ? EARLY_KICK_OFF : LATE_KICK_OFF;
        return List.of(LocalDateTime.of(days[dayIndex], time), LocalDateTime.of(days[2 + dayIndex], time));
    }
}
