package com.apexucl.bl.controller;

import com.apexucl.bl.domain.Club;
import com.apexucl.bl.domain.Fixture;
import com.apexucl.bl.domain.FixtureSchedule;
import com.apexucl.bl.domain.FixtureStatus;
import com.apexucl.bl.domain.Tournament;
import com.apexucl.bl.domain.TournamentStage;
import com.apexucl.bl.domain.ValidationReport;
import com.apexucl.bl.domain.Venue;
import com.apexucl.bl.service.ScheduleValidator;
import com.apexucl.bl.service.SwissFixtureGenerator;
import com.apexucl.db.ClubRepository;
import com.apexucl.db.FixtureRepository;
import com.apexucl.db.TournamentRepository;
import com.apexucl.db.ValidationReportRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * Controller (GRASP) for UC-04 Generate Swiss-Model Fixtures, UC-05 Validate
 * Fixture Constraints and UC-06 Reschedule League Phase Fixture.
 */
public class FixtureController {

    /** UC-06 step 5: each club needs 48 hours between matches. */
    public static final int RECOVERY_HOURS = 48;
    /** Rescheduled league matches must still be played before the knockout play-offs. */
    public static final LocalDate LEAGUE_PHASE_DEADLINE = LocalDate.of(2026, 2, 16);
    public static final LocalDate LEAGUE_PHASE_START = LocalDate.of(2025, 9, 1);

    private final Tournament tournament;
    private final SwissFixtureGenerator generator;
    private final ScheduleValidator validator;
    private final FixtureRepository fixtureRepo;
    private final ValidationReportRepository reportRepo;
    private final TournamentRepository tournamentRepo;
    private final ClubRepository clubRepo;

    private Fixture selected;
    private ValidationReport lastReport;

    public FixtureController(Tournament tournament, SwissFixtureGenerator generator, ScheduleValidator validator,
                             FixtureRepository fixtureRepo, ValidationReportRepository reportRepo,
                             TournamentRepository tournamentRepo, ClubRepository clubRepo) {
        this.tournament = tournament;
        this.generator = generator;
        this.validator = validator;
        this.fixtureRepo = fixtureRepo;
        this.reportRepo = reportRepo;
        this.tournamentRepo = tournamentRepo;
        this.clubRepo = clubRepo;
    }

    // ---- UC-04 ----------------------------------------------------------------------------------------

    /** UC-04 steps 1-5: builds a draft 144-fixture schedule (not saved until approved). */
    public FixtureSchedule generateSwissFixtures() {
        FixtureSchedule s = tournament.createSchedule();                     // 1.1
        try {
            generator.generate(tournament.getPots(), s);                      // 1.2, 1.3
        } catch (RuntimeException e) {
            tournament.discardDraftSchedule();
            throw e;
        }
        lastReport = null;
        return s;
    }

    /** UC-04 steps 6-7: approves the draft and saves all 144 fixtures as SCHEDULED. */
    public FixtureStatus approveSchedule() {
        FixtureSchedule s = tournament.getSchedule();
        if (s == null) {
            throw new IllegalStateException("Generate the fixtures first.");
        }
        if (s.isApproved()) {
            throw new IllegalStateException("The schedule is already approved.");
        }
        s.approve();                                                          // 2.1
        for (Fixture f : s.getFixtures()) {
            if (!f.hasFinalResult()) {
                f.setStatus(FixtureStatus.SCHEDULED);                         // 2.2
            }
        }
        try {
            fixtureRepo.saveSchedule(s);                                      // 2.3
        } catch (RuntimeException e) {
            s.restoreApproval(false);
            throw e;
        }
        tournament.advanceTo(TournamentStage.LEAGUE_PHASE);
        tournamentRepo.saveStage(tournament);
        return FixtureStatus.SCHEDULED;
    }

    public int getLastAttempts() {
        return generator.getLastAttempts();
    }

    // ---- UC-05 ----------------------------------------------------------------------------------------

    /** UC-05: runs every UEFA rule over the schedule; approved schedules keep the report in the database. */
    public ValidationReport runComplianceAudit(String scheduleId) {
        FixtureSchedule s = tournament.getSchedule();
        if (s == null) {
            throw new IllegalStateException("There is no schedule to audit yet.");
        }
        if (scheduleId != null && !scheduleId.equals(s.getScheduleId())) {
            throw new IllegalArgumentException("Unknown schedule " + scheduleId + ".");
        }
        ValidationReport r = validator.validate(s);                           // 1.1
        if (s.isApproved()) {
            reportRepo.save(r);
        }
        lastReport = r;
        return r;
    }

    public ValidationReport getLastReport() {
        return lastReport;
    }

    // ---- UC-06 ----------------------------------------------------------------------------------------

    /** UC-06 step 1. */
    public Fixture selectFixture(String fixtureId) {
        Fixture f = fixtureRepo.findById(fixtureId);                          // 1.1
        if (f == null) {
            throw new IllegalArgumentException("Select a fixture from the approved schedule.");
        }
        selected = f;
        return f;
    }

    /** UC-06 steps 2-3: opens the reschedule dialog for the selected fixture. */
    public Fixture requestReschedule() {
        if (selected == null) {
            throw new IllegalStateException("Select a fixture first.");
        }
        if (selected.getStatus() == FixtureStatus.COMPLETED) {
            throw new IllegalStateException("A completed fixture cannot be rescheduled.");
        }
        return selected;
    }

    /** UC-06 steps 4-7: moves the fixture if neither club loses its 48-hour recovery (extension 5a). */
    public FixtureStatus submitNewSchedule(String fixtureId, LocalDate newDate, LocalTime kickOff, String venueId) {
        Fixture f = selectFixture(fixtureId);
        requestReschedule();
        if (newDate == null || kickOff == null) {
            throw new IllegalArgumentException("Enter the new date and kick-off time.");
        }
        if (newDate.isBefore(LEAGUE_PHASE_START) || newDate.isAfter(LEAGUE_PHASE_DEADLINE)) {
            throw new IllegalArgumentException("League phase matches must be played between "
                    + LEAGUE_PHASE_START + " and " + LEAGUE_PHASE_DEADLINE + ".");
        }
        Venue v = venueId == null || venueId.isBlank() ? f.getVenue() : fixtureRepo.findVenue(venueId); // 3.1
        if (v == null) {
            throw new IllegalArgumentException("Choose a valid venue.");
        }
        LocalDateTime newKickOff = LocalDateTime.of(newDate, kickOff);
        for (Club club : List.of(f.getHomeClub(), f.getAwayClub())) {
            if (club.hasMatchWithin(newKickOff, RECOVERY_HOURS, f)) {         // 3.2
                throw new IllegalArgumentException("Date clash: " + club.getName() + " would have less than "
                        + RECOVERY_HOURS + " hours of rest. Choose another date.");  // 5a
            }
        }
        LocalDateTime oldKickOff = f.getKickOff();
        Venue oldVenue = f.getVenue();
        FixtureStatus oldStatus = f.getStatus();
        f.reschedule(newDate, kickOff, v);                                    // 3.3
        f.setStatus(FixtureStatus.RESCHEDULED);                               // 3.4
        try {
            fixtureRepo.save(f);                                              // 3.5 COMMIT / ROLLBACK
        } catch (RuntimeException e) {
            f.reschedule(oldKickOff.toLocalDate(), oldKickOff.toLocalTime(), oldVenue);
            f.setStatus(oldStatus);
            throw e;
        }
        return FixtureStatus.RESCHEDULED;
    }

    // ---- queries --------------------------------------------------------------------------------------

    public FixtureSchedule getSchedule() {
        return tournament.getSchedule();
    }

    public List<Venue> getVenues() {
        return clubRepo.findAllVenues();
    }

    public boolean arePotsLocked() {
        return tournament.arePotsLocked();
    }
}
