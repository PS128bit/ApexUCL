-- =====================================================================
-- ApexUCL reference data. Runs after schema.sql on every start-up;
-- INSERT IGNORE keeps existing rows untouched.
-- Demo logins:  admin / admin123  (Tournament Admin)
--               official / official123  (Match Official)
-- =====================================================================

INSERT IGNORE INTO tournaments (tournament_id, season, format, number_of_clubs, current_stage) VALUES
    ('UCL-2025-26', '2025/26', '36-team Swiss-model league phase + knockouts', 36, 'REGISTRATION');

INSERT IGNORE INTO user_accounts (user_id, username, password_hash, user_role, department, official_role, failed_attempts, is_locked) VALUES
    ('admin', 'Tournament Admin', 'abe608b61c504ccc642b562c95d9a7263e4c7d25c5c2067121e26587b1d0c858', 'ADMIN', 'UEFA Competitions', NULL, 0, 0),
    ('official', 'Match Official', '61656f20dcd9c42622fd8dfb45a6e8214e294c269c3caa2d7695e204b79282bb', 'OFFICIAL', NULL, 'Match Delegate', 0, 0);

INSERT IGNORE INTO national_associations (association_code, association_name) VALUES
    ('AUT', 'Austria'),
    ('AZE', 'Azerbaijan'),
    ('BEL', 'Belgium'),
    ('BUL', 'Bulgaria'),
    ('CRO', 'Croatia'),
    ('CYP', 'Cyprus'),
    ('CZE', 'Czechia'),
    ('DEN', 'Denmark'),
    ('ENG', 'England'),
    ('ESP', 'Spain'),
    ('FRA', 'France'),
    ('GER', 'Germany'),
    ('GRE', 'Greece'),
    ('HUN', 'Hungary'),
    ('ISR', 'Israel'),
    ('ITA', 'Italy'),
    ('KAZ', 'Kazakhstan'),
    ('NED', 'Netherlands'),
    ('NOR', 'Norway'),
    ('POL', 'Poland'),
    ('POR', 'Portugal'),
    ('ROU', 'Romania'),
    ('SCO', 'Scotland'),
    ('SRB', 'Serbia'),
    ('SUI', 'Switzerland'),
    ('SVK', 'Slovakia'),
    ('SWE', 'Sweden'),
    ('TUR', 'Türkiye'),
    ('UKR', 'Ukraine');

INSERT IGNORE INTO seeding_pots (pot_number, capacity, is_locked) VALUES
    (1, 9, 0), (2, 9, 0), (3, 9, 0), (4, 9, 0);

INSERT IGNORE INTO tie_breaker_rules (priority, criterion) VALUES
    (1, 'POINTS'),
    (2, 'GOAL_DIFFERENCE'),
    (3, 'GOALS_FOR'),
    (4, 'AWAY_GOALS'),
    (5, 'WINS'),
    (6, 'AWAY_WINS'),
    (7, 'CLUB_COEFFICIENT');
