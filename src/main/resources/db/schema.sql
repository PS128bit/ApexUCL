-- =====================================================================
-- ApexUCL database schema (MySQL 8 / MariaDB 10.4+, e.g. XAMPP)
-- One table per persistent class of the D5 design class diagram.
-- The application runs this script automatically at start-up; every
-- statement is idempotent (CREATE ... IF NOT EXISTS).
-- =====================================================================

CREATE TABLE IF NOT EXISTS tournaments (
    tournament_id    VARCHAR(20)  NOT NULL,
    season           VARCHAR(10)  NOT NULL,
    format           VARCHAR(60)  NOT NULL,
    number_of_clubs  INT          NOT NULL DEFAULT 36,
    current_stage    VARCHAR(20)  NOT NULL DEFAULT 'REGISTRATION',
    CONSTRAINT pk_tournaments PRIMARY KEY (tournament_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS user_accounts (
    user_id          VARCHAR(40)  NOT NULL,
    username         VARCHAR(80)  NOT NULL,
    password_hash    CHAR(64)     NOT NULL,
    user_role        VARCHAR(20)  NOT NULL,
    department       VARCHAR(80)  NULL,
    official_role    VARCHAR(80)  NULL,
    failed_attempts  INT          NOT NULL DEFAULT 0,
    is_locked        TINYINT(1)   NOT NULL DEFAULT 0,
    CONSTRAINT pk_user_accounts PRIMARY KEY (user_id),
    CONSTRAINT ck_user_role CHECK (user_role IN ('ADMIN', 'OFFICIAL'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS national_associations (
    association_code CHAR(3)      NOT NULL,
    association_name VARCHAR(60)  NOT NULL,
    CONSTRAINT pk_national_associations PRIMARY KEY (association_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS venues (
    venue_id         VARCHAR(30)  NOT NULL,
    stadium_name     VARCHAR(100) NOT NULL,
    city             VARCHAR(60)  NOT NULL,
    capacity         INT          NOT NULL,
    CONSTRAINT pk_venues PRIMARY KEY (venue_id),
    CONSTRAINT ck_venue_capacity CHECK (capacity > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS seeding_pots (
    pot_number       TINYINT      NOT NULL,
    capacity         TINYINT      NOT NULL DEFAULT 9,
    is_locked        TINYINT(1)   NOT NULL DEFAULT 0,
    CONSTRAINT pk_seeding_pots PRIMARY KEY (pot_number),
    CONSTRAINT ck_pot_number CHECK (pot_number BETWEEN 1 AND 4)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS clubs (
    club_id          VARCHAR(10)  NOT NULL,
    club_name        VARCHAR(80)  NOT NULL,
    association_code CHAR(3)      NOT NULL,
    home_venue_id    VARCHAR(30)  NULL,
    coefficient      DECIMAL(7,3) NOT NULL,
    is_title_holder  TINYINT(1)   NOT NULL DEFAULT 0,
    registered_on    DATE         NOT NULL,
    pot_number       TINYINT      NULL,
    CONSTRAINT pk_clubs PRIMARY KEY (club_id),
    CONSTRAINT uq_clubs_name UNIQUE (club_name),
    CONSTRAINT fk_clubs_association FOREIGN KEY (association_code) REFERENCES national_associations (association_code),
    CONSTRAINT fk_clubs_venue FOREIGN KEY (home_venue_id) REFERENCES venues (venue_id) ON DELETE SET NULL,
    CONSTRAINT fk_clubs_pot FOREIGN KEY (pot_number) REFERENCES seeding_pots (pot_number) ON DELETE SET NULL,
    CONSTRAINT ck_clubs_coefficient CHECK (coefficient >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS players (
    player_id        VARCHAR(20)  NOT NULL,
    club_id          VARCHAR(10)  NOT NULL,
    player_name      VARCHAR(80)  NOT NULL,
    shirt_number     INT          NOT NULL,
    playing_position VARCHAR(20)  NOT NULL,
    player_status    VARCHAR(20)  NOT NULL DEFAULT 'AVAILABLE',
    CONSTRAINT pk_players PRIMARY KEY (player_id),
    CONSTRAINT uq_players_shirt UNIQUE (club_id, shirt_number),
    CONSTRAINT fk_players_club FOREIGN KEY (club_id) REFERENCES clubs (club_id) ON DELETE CASCADE,
    CONSTRAINT ck_players_shirt CHECK (shirt_number BETWEEN 1 AND 99)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS fixture_schedules (
    schedule_id      VARCHAR(30)  NOT NULL,
    generated_on     DATETIME     NOT NULL,
    total_fixtures   INT          NOT NULL,
    is_approved      TINYINT(1)   NOT NULL DEFAULT 0,
    CONSTRAINT pk_fixture_schedules PRIMARY KEY (schedule_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS fixtures (
    fixture_id       VARCHAR(20)  NOT NULL,
    schedule_id      VARCHAR(30)  NOT NULL,
    matchday         TINYINT      NOT NULL,
    home_club_id     VARCHAR(10)  NOT NULL,
    away_club_id     VARCHAR(10)  NOT NULL,
    venue_id         VARCHAR(30)  NULL,
    kick_off         DATETIME     NULL,
    fixture_status   VARCHAR(20)  NOT NULL DEFAULT 'SCHEDULED',
    CONSTRAINT pk_fixtures PRIMARY KEY (fixture_id),
    CONSTRAINT fk_fixtures_schedule FOREIGN KEY (schedule_id) REFERENCES fixture_schedules (schedule_id) ON DELETE CASCADE,
    CONSTRAINT fk_fixtures_home FOREIGN KEY (home_club_id) REFERENCES clubs (club_id),
    CONSTRAINT fk_fixtures_away FOREIGN KEY (away_club_id) REFERENCES clubs (club_id),
    CONSTRAINT fk_fixtures_venue FOREIGN KEY (venue_id) REFERENCES venues (venue_id) ON DELETE SET NULL,
    CONSTRAINT ck_fixtures_matchday CHECK (matchday BETWEEN 1 AND 8),
    CONSTRAINT ck_fixtures_clubs CHECK (home_club_id <> away_club_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS match_results (
    fixture_id       VARCHAR(20)  NOT NULL,
    home_goals       INT          NOT NULL,
    away_goals       INT          NOT NULL,
    is_final         TINYINT(1)   NOT NULL DEFAULT 1,
    recorded_at      DATETIME     NOT NULL,
    CONSTRAINT pk_match_results PRIMARY KEY (fixture_id),
    CONSTRAINT fk_match_results_fixture FOREIGN KEY (fixture_id) REFERENCES fixtures (fixture_id) ON DELETE CASCADE,
    CONSTRAINT ck_match_results_goals CHECK (home_goals >= 0 AND away_goals >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS match_events (
    event_id         INT          NOT NULL AUTO_INCREMENT,
    fixture_id       VARCHAR(20)  NOT NULL,
    event_minute     INT          NOT NULL,
    event_type       VARCHAR(20)  NOT NULL,
    player_id        VARCHAR(20)  NULL,
    credited_club_id VARCHAR(10)  NOT NULL,
    description      VARCHAR(160) NOT NULL,
    CONSTRAINT pk_match_events PRIMARY KEY (event_id),
    CONSTRAINT fk_match_events_result FOREIGN KEY (fixture_id) REFERENCES match_results (fixture_id) ON DELETE CASCADE,
    CONSTRAINT fk_match_events_player FOREIGN KEY (player_id) REFERENCES players (player_id) ON DELETE SET NULL,
    CONSTRAINT fk_match_events_club FOREIGN KEY (credited_club_id) REFERENCES clubs (club_id),
    CONSTRAINT ck_match_events_minute CHECK (event_minute BETWEEN 1 AND 120)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS disciplinary_records (
    record_id        VARCHAR(60)  NOT NULL,
    player_id        VARCHAR(20)  NOT NULL,
    fixture_id       VARCHAR(20)  NOT NULL,
    card_type        VARCHAR(10)  NOT NULL,
    card_minute      INT          NOT NULL,
    issued_on        DATE         NOT NULL,
    CONSTRAINT pk_disciplinary_records PRIMARY KEY (record_id),
    CONSTRAINT fk_disciplinary_player FOREIGN KEY (player_id) REFERENCES players (player_id) ON DELETE CASCADE,
    CONSTRAINT fk_disciplinary_fixture FOREIGN KEY (fixture_id) REFERENCES fixtures (fixture_id) ON DELETE CASCADE,
    CONSTRAINT ck_disciplinary_card CHECK (card_type IN ('YELLOW', 'RED')),
    CONSTRAINT ck_disciplinary_minute CHECK (card_minute BETWEEN 1 AND 120)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS suspensions (
    suspension_id    VARCHAR(70)  NOT NULL,
    player_id        VARCHAR(20)  NOT NULL,
    record_id        VARCHAR(60)  NOT NULL,
    reason           VARCHAR(100) NOT NULL,
    matches_banned   INT          NOT NULL DEFAULT 1,
    start_matchday   INT          NOT NULL,
    is_active        TINYINT(1)   NOT NULL DEFAULT 1,
    CONSTRAINT pk_suspensions PRIMARY KEY (suspension_id),
    CONSTRAINT fk_suspensions_player FOREIGN KEY (player_id) REFERENCES players (player_id) ON DELETE CASCADE,
    CONSTRAINT fk_suspensions_record FOREIGN KEY (record_id) REFERENCES disciplinary_records (record_id) ON DELETE CASCADE,
    CONSTRAINT ck_suspensions_matches CHECK (matches_banned >= 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS validation_reports (
    report_id        VARCHAR(30)  NOT NULL,
    schedule_id      VARCHAR(30)  NOT NULL,
    run_on           DATETIME     NOT NULL,
    is_compliant     TINYINT(1)   NOT NULL,
    violation_count  INT          NOT NULL,
    CONSTRAINT pk_validation_reports PRIMARY KEY (report_id),
    CONSTRAINT fk_validation_schedule FOREIGN KEY (schedule_id) REFERENCES fixture_schedules (schedule_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS constraint_violations (
    violation_id     INT          NOT NULL AUTO_INCREMENT,
    report_id        VARCHAR(30)  NOT NULL,
    violation_type   VARCHAR(40)  NOT NULL,
    description      VARCHAR(255) NOT NULL,
    fixture_id       VARCHAR(20)  NULL,
    CONSTRAINT pk_constraint_violations PRIMARY KEY (violation_id),
    CONSTRAINT fk_violations_report FOREIGN KEY (report_id) REFERENCES validation_reports (report_id) ON DELETE CASCADE,
    CONSTRAINT fk_violations_fixture FOREIGN KEY (fixture_id) REFERENCES fixtures (fixture_id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS tie_breaker_rules (
    priority         INT          NOT NULL,
    criterion        VARCHAR(30)  NOT NULL,
    CONSTRAINT pk_tie_breaker_rules PRIMARY KEY (priority),
    CONSTRAINT uq_tie_breaker_criterion UNIQUE (criterion)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS standing_entries (
    club_id          VARCHAR(10)  NOT NULL,
    rank_position    INT          NOT NULL,
    played           INT          NOT NULL DEFAULT 0,
    wins             INT          NOT NULL DEFAULT 0,
    draws            INT          NOT NULL DEFAULT 0,
    losses           INT          NOT NULL DEFAULT 0,
    goals_for        INT          NOT NULL DEFAULT 0,
    goals_against    INT          NOT NULL DEFAULT 0,
    goal_difference  INT          NOT NULL DEFAULT 0,
    away_goals       INT          NOT NULL DEFAULT 0,
    away_wins        INT          NOT NULL DEFAULT 0,
    points           INT          NOT NULL DEFAULT 0,
    qualification_tier VARCHAR(20) NULL,
    CONSTRAINT pk_standing_entries PRIMARY KEY (club_id),
    CONSTRAINT fk_standings_club FOREIGN KEY (club_id) REFERENCES clubs (club_id) ON DELETE CASCADE,
    CONSTRAINT ck_standings_rank CHECK (rank_position BETWEEN 1 AND 36)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS brackets (
    bracket_id       VARCHAR(20)  NOT NULL,
    created_on       DATETIME     NOT NULL,
    is_locked        TINYINT(1)   NOT NULL DEFAULT 0,
    CONSTRAINT pk_brackets PRIMARY KEY (bracket_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS knockout_ties (
    tie_id             VARCHAR(20) NOT NULL,
    knockout_stage     VARCHAR(10) NOT NULL,
    tie_format         VARCHAR(15) NOT NULL,
    seeded_club_id     VARCHAR(10) NULL,
    unseeded_club_id   VARCHAR(10) NULL,
    seeded_aggregate   INT         NOT NULL DEFAULT 0,
    unseeded_aggregate INT         NOT NULL DEFAULT 0,
    winner_club_id     VARCHAR(10) NULL,
    decided_by         VARCHAR(15) NULL,
    bracket_id         VARCHAR(20) NULL,
    bracket_slot       INT         NULL,
    is_confirmed       TINYINT(1)  NOT NULL DEFAULT 0,
    CONSTRAINT pk_knockout_ties PRIMARY KEY (tie_id),
    CONSTRAINT fk_ties_seeded FOREIGN KEY (seeded_club_id) REFERENCES clubs (club_id),
    CONSTRAINT fk_ties_unseeded FOREIGN KEY (unseeded_club_id) REFERENCES clubs (club_id),
    CONSTRAINT fk_ties_winner FOREIGN KEY (winner_club_id) REFERENCES clubs (club_id),
    CONSTRAINT fk_ties_bracket FOREIGN KEY (bracket_id) REFERENCES brackets (bracket_id) ON DELETE CASCADE,
    CONSTRAINT ck_ties_format CHECK (tie_format IN ('TWO_LEGGED', 'SINGLE_MATCH'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS knockout_legs (
    tie_id           VARCHAR(20)  NOT NULL,
    leg_number       TINYINT      NOT NULL,
    seeded_hosts     TINYINT(1)   NOT NULL,
    kick_off         DATETIME     NULL,
    home_goals       INT          NULL,
    away_goals       INT          NULL,
    is_played        TINYINT(1)   NOT NULL DEFAULT 0,
    CONSTRAINT pk_knockout_legs PRIMARY KEY (tie_id, leg_number),
    CONSTRAINT fk_legs_tie FOREIGN KEY (tie_id) REFERENCES knockout_ties (tie_id) ON DELETE CASCADE,
    CONSTRAINT ck_legs_number CHECK (leg_number BETWEEN 1 AND 2)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
