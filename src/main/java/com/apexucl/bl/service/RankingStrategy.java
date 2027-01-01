package com.apexucl.bl.service;

import com.apexucl.bl.domain.StandingEntry;

import java.util.List;

/**
 * Strategy (GoF) for ordering the league table (UC-08 step 3).
 * Protected Variations: the tie-breaker rules can change without touching LeagueTable.
 */
public interface RankingStrategy {

    /** Sorts the entries and gives each a distinct rank from 1. */
    void rank(List<StandingEntry> entries);

    String getName();
}
