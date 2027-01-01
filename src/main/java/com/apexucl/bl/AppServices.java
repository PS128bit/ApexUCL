package com.apexucl.bl;

import com.apexucl.bl.controller.AuthController;
import com.apexucl.bl.controller.ClubController;
import com.apexucl.bl.controller.DemoController;
import com.apexucl.bl.controller.FixtureController;
import com.apexucl.bl.controller.KnockoutController;
import com.apexucl.bl.controller.MatchdayController;
import com.apexucl.bl.controller.StandingsController;
import com.apexucl.bl.domain.Bracket;
import com.apexucl.bl.domain.Club;
import com.apexucl.bl.domain.FixtureSchedule;
import com.apexucl.bl.domain.KnockoutTie;
import com.apexucl.bl.domain.LeagueTable;
import com.apexucl.bl.domain.Player;
import com.apexucl.bl.domain.SeedingPot;
import com.apexucl.bl.domain.TieBreakerRule;
import com.apexucl.bl.domain.Tournament;
import com.apexucl.bl.service.CountryProtectionRule;
import com.apexucl.bl.service.ForeignAssociationLimitRule;
import com.apexucl.bl.service.HomeAwayBalanceRule;
import com.apexucl.bl.service.MatchResultPublisher;
import com.apexucl.bl.service.PasswordHasher;
import com.apexucl.bl.service.RankingStrategy;
import com.apexucl.bl.service.SampleDataProvider;
import com.apexucl.bl.service.ScheduleValidator;
import com.apexucl.bl.service.SeasonCalendar;
import com.apexucl.bl.service.StandardTieFactory;
import com.apexucl.bl.service.SwissFixtureGenerator;
import com.apexucl.bl.service.UEFACoefficientAdapter;
import com.apexucl.bl.service.UEFATieBreakerStrategy;
import com.apexucl.db.ClubRepository;
import com.apexucl.db.DatabaseConnection;
import com.apexucl.db.FixtureRepository;
import com.apexucl.db.KnockoutRepository;
import com.apexucl.db.PlayerRepository;
import com.apexucl.db.StandingsRepository;
import com.apexucl.db.TournamentRepository;
import com.apexucl.db.UserRepository;
import com.apexucl.db.ValidationReportRepository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Singleton composition root of the business layer: creates the repositories,
 * services and controllers, and loads the saved tournament from the database.
 * The UI only ever talks to the controllers it gets from here.
 */
public final class AppServices {

    private static AppServices instance;

    private final DatabaseConnection db = DatabaseConnection.getInstance();
    private final UserRepository userRepo = new UserRepository(db);
    private final ClubRepository clubRepo = new ClubRepository(db);
    private final PlayerRepository playerRepo = new PlayerRepository(db);
    private final FixtureRepository fixtureRepo = new FixtureRepository(db, clubRepo);
    private final ValidationReportRepository reportRepo = new ValidationReportRepository(db);
    private final StandingsRepository standingsRepo = new StandingsRepository(db);
    private final KnockoutRepository knockoutRepo = new KnockoutRepository(db);
    private final TournamentRepository tournamentRepo = new TournamentRepository(db);

    private final SeasonCalendar calendar = new SeasonCalendar();
    private final SampleDataProvider samples = new SampleDataProvider();
    private final AuthController auth = new AuthController(userRepo, new PasswordHasher());

    private Tournament tournament;
    private ClubController clubs;
    private FixtureController fixtures;
    private MatchdayController matchday;
    private StandingsController standings;
    private KnockoutController knockout;
    private DemoController demo;

    private AppServices() {
    }

    public static synchronized AppServices get() {
        if (instance == null) {
            instance = new AppServices();
        }
        return instance;
    }

    /** Creates the schema if needed and loads the tournament. Throws DataAccessException when MySQL is down. */
    public synchronized void start() {
        db.initialiseSchema();
        load();
    }

    /** Re-reads everything from the database (after a demo reset). */
    public synchronized void reload() {
        clubRepo.clearCache();
        load();
    }

    private void load() {
        Tournament t = tournamentRepo.load();

        List<Club> clubList = clubRepo.findAllClubs();
        for (Club c : clubList) {
            t.restoreClub(c);
        }
        List<SeedingPot> pots = clubRepo.loadPots(clubList);
        if (!pots.isEmpty()) {
            t.restorePots(pots);
        }
        Map<String, Club> clubsById = new HashMap<>();
        for (Club c : clubList) {
            clubsById.put(c.getClubId(), c);
        }
        playerRepo.loadSquads(clubsById);
        Map<String, Player> playersById = new HashMap<>();
        for (Club c : clubList) {
            for (Player p : c.getSquad()) {
                playersById.put(p.getPlayerId(), p);
            }
        }

        FixtureSchedule schedule = fixtureRepo.loadSchedule(clubsById, playersById);
        if (schedule != null) {
            t.restoreSchedule(schedule);
        }
        playerRepo.loadDiscipline(playersById, schedule);

        List<TieBreakerRule> rules = standingsRepo.loadRules();
        RankingStrategy strategy = new UEFATieBreakerStrategy(rules);
        LeagueTable table = new LeagueTable(strategy, rules.isEmpty() ? UEFATieBreakerStrategy.defaultRules() : rules);
        if (standingsRepo.loadInto(table, clubsById) == 0 && t.arePotsLocked()) {
            table.initialise(t.getClubs());
        }
        t.setLeagueTable(table);

        for (KnockoutTie tie : knockoutRepo.loadPlayoffTies(clubsById)) {
            t.addTie(tie);
        }
        Bracket bracket = knockoutRepo.loadBracket(clubsById);
        if (bracket != null) {
            t.restoreBracket(bracket);
        }

        // Observer wiring: the table recalculates itself, then the new table is saved.
        MatchResultPublisher publisher = new MatchResultPublisher();
        publisher.subscribe(table);
        publisher.subscribe(result -> standingsRepo.saveAll(table));

        this.tournament = t;
        this.clubs = new ClubController(t, new UEFACoefficientAdapter(), clubRepo, playerRepo, standingsRepo);
        this.fixtures = new FixtureController(t, new SwissFixtureGenerator(calendar),
                new ScheduleValidator(List.of(new CountryProtectionRule(), new ForeignAssociationLimitRule(),
                        new HomeAwayBalanceRule())),
                fixtureRepo, reportRepo, tournamentRepo, clubRepo);
        this.matchday = new MatchdayController(t, fixtureRepo, playerRepo, publisher);
        this.standings = new StandingsController(t, table, strategy, standingsRepo);
        this.knockout = new KnockoutController(t, table, new StandardTieFactory(calendar), knockoutRepo, tournamentRepo);
        this.demo = new DemoController(t, clubRepo, playerRepo, tournamentRepo, matchday, knockout, samples);
    }

    /** Makes a freshly approved/imported schedule visible to FixtureRepository.findById. */
    public void registerSchedule(FixtureSchedule schedule) {
        fixtureRepo.register(schedule);
    }

    public AuthController auth() { return auth; }
    public ClubController clubs() { return clubs; }
    public FixtureController fixtures() { return fixtures; }
    public MatchdayController matchday() { return matchday; }
    public StandingsController standings() { return standings; }
    public KnockoutController knockout() { return knockout; }
    public DemoController demo() { return demo; }
    public Tournament tournament() { return tournament; }
    public String databaseTarget() { return db.describeTarget(); }

    public void shutdown() {
        db.close();
    }
}
