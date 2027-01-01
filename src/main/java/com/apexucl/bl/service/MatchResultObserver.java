package com.apexucl.bl.service;

import com.apexucl.bl.domain.MatchResult;

/** Observer (GoF): anything that must react when a match result is confirmed (UC-07 step 8). */
@FunctionalInterface
public interface MatchResultObserver {

    void onResultConfirmed(MatchResult result);
}
