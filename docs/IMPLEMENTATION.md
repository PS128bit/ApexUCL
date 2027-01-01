# ApexUCL – Implementation notes (design ↔ code)

This file maps the deliverables (D3 use cases, D4 domain model and SSDs, D5 class and sequence diagrams) to the Java code, so every model element can be traced.

## 1. Three layers

| Layer | Package | Contents |
| --- | --- | --- |
| UI (JavaFX) | `com.apexucl.ui` | `ApexUCLApp`, `LoginView`, `MainShell` and one `ModuleView` subclass per screen. It only calls controllers. |
| Business logic | `com.apexucl.bl.controller` | The 6 GRASP controllers from D5, plus `DemoController` for presentation shortcuts. |
| | `com.apexucl.bl.domain` | Domain classes and enumerations from the D4 domain model and the D5 class diagram. |
| | `com.apexucl.bl.service` | Pure fabrications, the GoF interfaces and their implementations. |
| | `com.apexucl.bl.AppServices` | Composition root (Singleton). It wires the repositories, services and controllers. |
| Database | `com.apexucl.db` | `DatabaseConnection` (Singleton) and the repositories. Only this package contains SQL. |

The layers depend in one direction only: UI → BL → DB. Domain classes never touch JDBC.

## 2. Use cases → screens → system operations

Each SSD system event from D4 is a public method with the same name on the controller shown in the D5 sequence diagram.

| UC | Screen | Controller | System operations (SSD events) |
| --- | --- | --- | --- |
| UC-01 Authenticate System User | Login | `AuthController` | `launchApplication()`, `login(userId, password)` |
| UC-02 Manage Club Registrations & Coefficients | Clubs & Coefficients | `ClubController` | `openClubRegistration()`, `fetchCoefficient(name, countryCode)`, `confirmClubEntry()`; 4a `enterCoefficientManually`; 7a `updateExistingClub`; CRUD `updateClub`, `deleteClub`, `addPlayer`, `updatePlayer`, `removePlayer` |
| UC-03 Assign Clubs to Seeding Pots | Seeding Pots | `ClubController` | `generateSeedingPots()`, `lockPotAllocations()` |
| UC-04 Generate Swiss-Model Fixtures | Fixtures | `FixtureController` | `generateSwissFixtures()`, `approveSchedule()` |
| UC-05 Validate Fixture Constraints | Compliance Audit | `FixtureController` | `runComplianceAudit(scheduleId)` |
| UC-06 Reschedule League Phase Fixture | Fixtures (double-click a row) | `FixtureController` | `selectFixture(id)`, `requestReschedule()`, `submitNewSchedule(id, date, kickOff, venueId)` |
| UC-07 Record Match Events & Final Scoreline | Matchday Console | `MatchdayController` | `selectFixture(id)`, `enterScore(h, a)`, `logMatchEvent(minute, type, playerId)`, `submitResult("FINAL")`, `confirmSubmission()` |
| UC-08 Recalculate Standings | League Table (also automatic) | `StandingsController` / `LeagueTable.onResultConfirmed` | `recalculateTable()` |
| UC-09 Manage Disciplinary Records | Discipline | `MatchdayController` | `openDisciplinaryPanel(fixtureId)`, `recordCard(playerId, clubId, minute, cardType)`, `deleteCard(record)` |
| UC-10 Partition into Qualification Tiers | League Table | `StandingsController` | `partitionQualificationTiers()` |
| UC-11 Seed Knockout Play-off Pairings | Knockout Play-offs | `KnockoutController` | `generatePlayoffPairings()`, `confirmPairings()`, `recordLegResult(...)`, `resolveTie(...)` |
| UC-12 Generate Round of 16 Bracket | Round of 16 Bracket | `KnockoutController` | `initializeRound16Tree()`, `lockBracket()` |

Every extension in D3 is handled in code:

- UC-01: 4a invalid credentials; 4b lock after 3 failed attempts.
- UC-02: 4a manual coefficient entry; 7a duplicate → update or cancel.
- UC-03: 3a tie at a pot boundary → automated draw, with a note shown; 4a title holder placed in Pot 1, slot 1.
- UC-04: 3a deadlock → restart with a new seed.
- UC-05: 3a/4a violations listed in red.
- UC-06: 5a 48-hour rest clash rejected.
- UC-07: 4a invalid score shown in red.
- UC-08: 4a coefficient as the last tie-breaker.
- UC-09: 2a non-rostered player rejected.
- UC-10: 2a text badges shown next to the row colours.
- UC-11: 3a same-association pairing swapped with the neighbouring tie.
- UC-12: 3a extra time or penalties decide a level tie.

## 3. OOP principles

- **Encapsulation**
  - Every field is `private`.
  - State changes go through methods that check the rules, for example `Club.updateCoefficient`, `MatchResult.addEvent` and `SeedingPot.addClub`.
  - Collections are returned unmodifiable.
- **Abstraction**
  - Abstract classes: `UserAccount`, `KnockoutTie`, `ModuleView`.
  - Interfaces: `CoefficientService`, `FixtureConstraint`, `RankingStrategy`, `MatchResultObserver`, `KnockoutTieFactory`.
- **Inheritance**
  - `TournamentAdmin` and `MatchOfficial` extend `UserAccount`.
  - `TwoLeggedKnockoutTie` and `SingleMatchTie` extend `KnockoutTie`.
  - Each screen extends `ModuleView`.
- **Polymorphism**, always called through the parent type with no `if`/`instanceof`:
  - `user.getPermittedModules()` builds the sidebar.
  - `rule.check(...)` runs inside `ScheduleValidator`.
  - `tie.createLegs()` / `tie.getAggregateWinner()`.
  - `strategy.rank(...)`.
  - `observer.onResultConfirmed(...)`.
  - `view.refresh()` is called by the shell.
  - Each `TieBreakerCriterion` constant overrides `compare()`.

## 4. GRASP and GoF

| Pattern | Where |
| --- | --- |
| Controller | `AuthController`, `ClubController`, `FixtureController`, `MatchdayController`, `StandingsController`, `KnockoutController` |
| Creator | `Tournament` (clubs, pots, schedule, bracket), `FixtureSchedule` (fixtures), `Fixture` (result), `MatchResult` (events), `Player` (cards, suspensions), `ValidationReport` (violations), `KnockoutTie` (legs) |
| Information Expert | `Club.hasMatchWithin`, `Player.countYellowCards`, `StandingEntry.update`, `LeagueTable.getEntriesByRank`, `SeedingPot.lock`, `Bracket.nextSlot` |
| Low Coupling | Repositories keep JDBC out of the domain; `MatchResultPublisher` decouples the matchday console from the table |
| High Cohesion | Six controllers split by area; `SwissFixtureGenerator` does only fixture generation |
| Protected Variations | `CoefficientService`, `FixtureConstraint`, `RankingStrategy`, `MatchResultObserver`, `KnockoutTieFactory` |
| Pure Fabrication / Indirection | Repositories, `PasswordHasher`, `SwissFixtureGenerator`, `ScheduleValidator`, `SeasonCalendar`, `UEFACoefficientAdapter`, `MatchResultPublisher` |
| GoF Strategy | `RankingStrategy` ← `UEFATieBreakerStrategy` (data-driven by `tie_breaker_rules`) |
| GoF Observer | `MatchResultPublisher` → `LeagueTable` (and a second observer that saves the table) |
| GoF Factory | `KnockoutTieFactory` ← `StandardTieFactory` (two legs, or a single-match Final) |
| GoF Adapter | `UEFACoefficientAdapter` adapts the UEFA coefficient feed to `CoefficientService` |
| GoF Singleton | `DatabaseConnection`, `AppServices` |

## 5. Database (MySQL / MariaDB via JDBC)

The schema is in `src/main/resources/db/schema.sql` and the reference data in `seed.sql`. Both run automatically at start-up.

There are 20 tables, one per persistent class:

- `tournaments`, `user_accounts`
- `national_associations`, `venues`, `seeding_pots`, `clubs`, `players`
- `fixture_schedules`, `fixtures`, `match_results`, `match_events`
- `disciplinary_records`, `suspensions`
- `validation_reports`, `constraint_violations`
- `tie_breaker_rules`, `standing_entries`
- `brackets`, `knockout_ties`, `knockout_legs`

Data handling and validation:

- **Transactions:** every write runs in `DatabaseConnection.inTransaction` (COMMIT, or ROLLBACK on any error), as UC-06 requires.
- **Errors:** SQL errors become a `DataAccessException` with a readable message. The UI shows it in a dialog.
- **Input validation:** every text field is checked (required, numeric range, date/time format). Invalid fields turn red. The domain classes check the same rules again.
- **CRUD:**
  - Create: clubs, players, results, cards, ties.
  - Read: everything loads at start-up.
  - Update: club edits, reschedules, leg results.
  - Delete: clubs, players, cards, and the season reset.

## 6. Where the code goes beyond the D5 class diagram

Making the design runnable needed these additions, which the submitted D5 diagram does not show.

1. **Repositories:** add `PlayerRepository`, `StandingsRepository`, `KnockoutRepository`, `ValidationReportRepository`, `TournamentRepository` and `DatabaseConnection` (Singleton). D5 only had User, Club and Fixture repositories.
2. **`KnockoutController`:** add `recordLegResult(tieId, legNumber, homeGoals, awayGoals)` and `resolveTie(tieId, winnerClubId, method)`. No use case covered entering knockout scores, but UC-12's precondition needs them.
3. **`UserAccount`:**
   - Add `getPermittedModules()` and `getDashboardTitle()`; both are overridden in each subclass.
   - Remove the redundant `role` attribute; `getRole()` is overridden instead.
   - Add the new enum `AppModule`.
4. **Tie-breakers:**
   - Add the new enum `TieBreakerCriterion`; each constant overrides `compare()`.
   - `TieBreakerRule.criterion` changes from `String` to that enum.
5. **`FixtureConstraint`:** add `getName()`.
6. **`ClubController`:** add `enterCoefficientManually`, `setPendingDetails`, `updateExistingClub`, `updateClub`, `deleteClub`, `addPlayer`, `updatePlayer`, `removePlayer`.
7. **`MatchdayController`:** add `cancelEntry`, `deleteCard`, `getSuspensionBulletin`.
8. **New services:** `SeasonCalendar` (match dates) and `SampleDataProvider` (2025/26 data).
9. **Wiring and demo:** add `AppServices` (composition root) and `DemoController` (presentation shortcuts, not a use case).
10. **`MatchEvent`:** add `creditedClub`, needed for own goals.
11. **`Club`:** add `getPlayer()` / `addPlayer()`.

## 7. Seed data

The demo data is the real **2025/26 UEFA Champions League league phase**, from UEFA.com:

- the 36 clubs with their coefficients and pots;
- all 144 fixtures with their real dates;
- every final score.

Kick-off times follow UEFA's slot pattern: on each night, the first two listed games are at 18:45 CET and the rest at 21:00. Matchday 8 was all at 21:00. Replaying the results reproduces the official final table exactly, with Arsenal 1st on 24 points and Kairat 36th; a unit test checks this.

The squads are a sample of each club's players, used for goal events and cards. Shirt numbers are illustrative. Knockout pairings and results after the league phase are generated by the app; they are not the real 2026 knockout ties.
