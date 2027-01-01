# ApexUCL

**Autonomous 36-Team Swiss-Model League & Knockout Orchestration System for the UEFA Champions League**

ApexUCL is a JavaFX desktop app with a MySQL database that runs the 36-team UEFA Champions League from club registration to the Final. It covers:

- seeding the clubs into four pots;
- generating the 144 league phase fixtures with a backtracking constraint solver;
- auditing the schedule against UEFA rules;
- recording results and cards;
- keeping a live table with the official tie-breakers;
- seeding the two-legged play-offs;
- building the fixed-path Round of 16 bracket through to the Final.

**[Try the web demo of the league engine](https://m-anas-portfolio-tau.vercel.app/apexucl)**, a browser version of the draw, table and bracket.

It ships with the real **2025/26** league phase: the 36 clubs, the 144 fixtures with their dates, and every final score. Replaying them reproduces the official final table exactly.

This is a semester project for **Software Design & Analysis (SDA), Fall 2026, Section G**.

---

## Run it (Windows + XAMPP)

1. **Start MySQL.** Open the XAMPP Control Panel and press **Start** next to *MySQL*.
   - Nothing else is needed: the `apexucl` database, its 20 tables and the reference data are created on first launch.
   - The defaults are `localhost:3306`, user `root` and no password. If yours differ, copy `src/main/resources/db/db.properties` into the project folder and edit it.
2. **Open the project as a Maven project**, using JDK 21 or later:
   - **Eclipse:** *File → Import → Existing Maven Projects*.
   - **VS Code:** open the folder; the Java extension picks up `pom.xml`.
   - **IntelliJ:** *Open* the folder.
3. **Run it** with one of these:
   - run `com.apexucl.ui.Launcher` (its `main` method), or
   - run `mvn javafx:run`, or
   - run `mvn package` and then `java -jar target/apexucl-1.0.0-all.jar`.
4. **Sign in** with one of the demo accounts:

| User ID | Password | Role |
| --- | --- | --- |
| `admin` | `admin123` | Tournament Admin (all screens) |
| `official` | `official123` | Match Official (matchday, discipline, table) |

An account locks after 3 wrong passwords. To unlock it, use *Demo Tools → Unlock all user accounts*, or run `UPDATE user_accounts SET is_locked = 0, failed_attempts = 0;`.

**Tests:** `mvn test` runs the JUnit 5 tests. They cover the seeding, the generator, the audit rules, the tie-breakers against the real 2025/26 table, discipline, the knockout ties and the bracket.

**Club badges:** club crests are trademarks, so the images are not in this repository. The app draws a shield in each club's colours instead. To use real crests, add them to `badges/` (see [badges/README.txt](badges/README.txt)).

The earlier D4 console payroll module is kept in `docs/d4-code-integration/`.

## Demo script (about 10 minutes)

1. **UC-01:** sign in as `admin`. One wrong password first shows the "attempts left" message.
2. **UC-02:**
   - In *Demo Tools*, choose **Register 35 (Kairat left for live demo)**.
   - In *Clubs & Coefficients*, type `Kairat`, choose `KAZ - Kazakhstan` and press **Fetch Coefficient**. It returns 5.500.
   - Enter Central Stadium, Almaty, capacity 23804, and press **Confirm Entry**. That makes 36 / 36.
   - To show the two extensions: registering `Arsenal` again triggers the duplicate prompt (7a); an unknown club triggers manual entry (4a).
3. **UC-03:** in *Seeding Pots*, press **Generate**. PSG is in Pot 1, slot 1 as title holder, and the pots match the real 2025/26 draw. Then press **Lock**.
4. **UC-04:** in *Fixtures*, press **Generate Swiss-Model Fixtures** and show the club × matchday matrix.
5. **UC-05:** in *Compliance Audit*, run the audit. It reports 100% UEFA compliant.
6. **Switch to the real schedule** (optional):
   - Go back to *Demo Tools* and choose **Import official 2025/26 fixtures**.
   - Audit it, then **Approve & Commit** it in *Fixtures*.
7. **UC-06:** double-click a fixture and move it two days later. Moving it next to another game for either club triggers the 48-hour clash.
8. **Replay results:** in *Demo Tools*, choose **Apply real results up to matchday 7**.
9. **UC-07:** in *Matchday Console*, record a matchday-8 game live, with goal events, the *Final* state and the confirmation summary. The table updates by itself (Observer).
10. **UC-09:** in *Discipline*, give a player three yellows or one red. They appear on the suspension bulletin.
11. **UC-08 / UC-10:**
    - Apply the remaining real results, then open *League Table*.
    - Press **Recalculate**, then **Partition Qualification Tiers**. Rows turn green, blue or red.
12. **UC-11:**
    - In *Knockout Play-offs*, press **Generate Pairings**. Leverkusen v Dortmund is swapped (same-association rule), then press **Confirm**.
    - Enter some legs by double-clicking a tie, or use *Demo Tools → Simulate current knockout round*.
13. **UC-12:**
    - In *Round of 16 Bracket*, press **Initialize**, then **Lock**.
    - Click a tie to enter its legs, or simulate round by round until the champion banner appears.

## What it does

| Area | What the system handles |
| --- | --- |
| Club registration | 36 clubs with association, 5-year UEFA coefficient (fetched via an adapter), stadium and squad |
| Seeding | Title holder to Pot 1, then descending coefficient, 9 per pot; ties at a boundary go to an automated draw |
| Fixture generation | Backtracking solver: 2 opponents per pot (1 home, 1 away), no domestic opponent, at most 2 opponents per foreign association, then an 8-colouring so every club plays once per matchday |
| Compliance audit | Country protection, foreign-association limit and 4 home / 4 away, as pluggable `FixtureConstraint` rules |
| Rescheduling | Date, kick-off and venue change with a 48-hour recovery rule, in one JDBC transaction |
| Match results | Score, goal events (checked against the score) and confirmation; the Observer updates the table |
| Standings | Points → GD → GF → Away Goals → Wins → Away Wins → Coefficient (Strategy, data-driven) |
| Qualification tiers | Direct R16 (1–8), Play-off (9–24), Eliminated (25–36), shown with colours and text badges |
| Discipline | Yellow/red cards; 3 yellows or 1 red bans the player for the next matchday; suspension bulletin |
| Knockout play-offs | 9 v 24 … 16 v 17, two legs, seeded club at home in leg 2, same-association swap |
| Round of 16 | Fixed paths R16 → QF → SF → Final (single match), extra time and penalties |

## Architecture

```
src/main/java/com/apexucl/
├── ui/                 JavaFX layer: ApexUCLApp, LoginView, MainShell, one ModuleView per screen
├── bl/                 Business logic layer
│   ├── AppServices     composition root (Singleton)
│   ├── controller/     AuthController, ClubController, FixtureController, MatchdayController,
│   │                   StandingsController, KnockoutController (+ DemoController)
│   ├── domain/         Tournament, Club, Player, SeedingPot, FixtureSchedule, Fixture, MatchResult,
│   │                   LeagueTable, StandingEntry, KnockoutTie (TwoLegged / SingleMatch), Bracket, ...
│   └── service/        SwissFixtureGenerator, ScheduleValidator + rules, UEFATieBreakerStrategy,
│                       MatchResultPublisher, StandardTieFactory, UEFACoefficientAdapter, ...
└── db/                 DatabaseConnection (Singleton) + repositories (the only SQL in the app)
src/main/resources/
├── db/                 schema.sql, seed.sql, db.properties
├── data/               2025/26 clubs, squads, fixtures + results, coefficient feed
└── css/                apexucl.css
```

The layers depend in one direction only: UI → BL → DB. The domain never touches JDBC.

**Patterns:**

- **GRASP:** Controller, Creator, Information Expert, Low Coupling, High Cohesion, Polymorphism, Pure Fabrication, Indirection, Protected Variations.
- **GoF:** Strategy, Observer, Factory, Adapter, Singleton.

For the full mapping of design elements to code, see **[docs/IMPLEMENTATION.md](docs/IMPLEMENTATION.md)**. It covers every use case and system operation, the OOP principles, the patterns, the database tables, and where the code goes beyond the D5 class diagram.

## Deliverables

| # | Deliverable | Contents | Status |
| --- | --- | --- | --- |
| D2 | Project Proposal | Overview, motivation, objectives, scope, tools | ✅ [PDF](docs/deliverables/GM1i230853_GM2i250789_G_D2.pdf) |
| D3 | Use Case Model | Use case diagram and 12 fully dressed use cases | ✅ [PDF](docs/deliverables/GM1i230853_GM2i250789_G_D3.pdf) |
| D4 | Domain Model & SSDs | Domain model, 12 system sequence diagrams | ✅ [PDF](docs/deliverables/GM1i230853_GM2i250789_G_D4.pdf) |
| D5 | Design | Design class diagram with GRASP, 12 sequence diagrams | ✅ [PDF](docs/deliverables/GM1i230853_GM2i250789_G_D5.pdf) |
| Final | Application | JavaFX + MySQL implementation of all 12 use cases | ✅ this repository |

## Tech stack

| Layer | Technology |
| --- | --- |
| Language | Java 21 |
| Desktop UI | JavaFX 21 (code-built screens, CSS theme) |
| Database | MySQL 8 / MariaDB (XAMPP) via JDBC (`mysql-connector-j`) |
| Build | Maven (`javafx-maven-plugin`, `maven-shade-plugin`) |
| Testing | JUnit 5 |
| Design | Draw.io / PlantUML |

## Data source

The league phase data is from UEFA.com and the official 2025/26 draw: clubs, coefficients, pots, fixture dates and results. Kick-off times follow UEFA's 18:45 / 21:00 slot pattern. The squads are a sample of each club's players for the event and card screens. Knockout ties after the league phase are produced by the app.

## Team

| Name | Roll No. | Roles |
| --- | --- | --- |
| Muhammad Anas | 23i-0853 | Team Manager, Lead Developer, UI/UX Developer |
| Aazan Muhammad Mustafa | 25i-0789 | QA Manager, Systems Analyst |

---

*ApexUCL is an academic project and is not affiliated with or endorsed by UEFA.*
