package com.apexucl.bl.service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure Fabrication that reads the bundled 2025/26 season data (CSV files under
 * resources/data). Used by the demo tools and by the first-run database seed.
 */
public class SampleDataProvider {

    public record SampleAssociation(String code, String name) { }

    public record SampleClub(String code, String name, String associationCode, double coefficient,
                             boolean titleHolder, String stadium, String city, int capacity) { }

    public record SamplePlayer(String clubCode, int shirtNumber, String name, String position) { }

    public record SampleFixture(int matchday, LocalDateTime kickOff, String homeCode, String awayCode,
                                int homeGoals, int awayGoals) { }

    public List<SampleAssociation> associations() {
        List<SampleAssociation> list = new ArrayList<>();
        for (String[] p : read("/data/associations.csv", 2)) {
            list.add(new SampleAssociation(p[0], p[1]));
        }
        return list;
    }

    public List<SampleClub> clubs() {
        List<SampleClub> list = new ArrayList<>();
        for (String[] p : read("/data/clubs_2025_26.csv", 8)) {
            list.add(new SampleClub(p[0], p[1], p[2], Double.parseDouble(p[3]), Boolean.parseBoolean(p[4]),
                    p[5], p[6], Integer.parseInt(p[7])));
        }
        return list;
    }

    public List<SamplePlayer> players() {
        List<SamplePlayer> list = new ArrayList<>();
        for (String[] p : read("/data/squads_2025_26.csv", 4)) {
            list.add(new SamplePlayer(p[0], Integer.parseInt(p[1]), p[2], p[3]));
        }
        return list;
    }

    public List<SamplePlayer> squadOf(String clubCode) {
        List<SamplePlayer> list = new ArrayList<>();
        for (SamplePlayer p : players()) {
            if (p.clubCode().equalsIgnoreCase(clubCode)) {
                list.add(p);
            }
        }
        return list;
    }

    /** The official 144 fixtures of 2025/26 with their real dates and final scores. */
    public List<SampleFixture> officialFixtures() {
        List<SampleFixture> list = new ArrayList<>();
        for (String[] p : read("/data/fixtures_2025_26.csv", 7)) {
            LocalDateTime kickOff = LocalDateTime.of(LocalDate.parse(p[1]), LocalTime.parse(p[2]));
            list.add(new SampleFixture(Integer.parseInt(p[0]), kickOff, p[3], p[4],
                    Integer.parseInt(p[5]), Integer.parseInt(p[6])));
        }
        return list;
    }

    private static List<String[]> read(String resource, int columns) {
        List<String[]> rows = new ArrayList<>();
        try (InputStream in = SampleDataProvider.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("Missing data file " + resource);
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank() || line.startsWith("#")) {
                    continue;
                }
                String[] parts = line.split(",", -1);
                if (parts.length < columns) {
                    throw new IllegalStateException("Bad line in " + resource + ": " + line);
                }
                for (int i = 0; i < parts.length; i++) {
                    parts[i] = parts[i].trim();
                }
                rows.add(parts);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + resource, e);
        }
        return rows;
    }
}
