package com.apexucl.bl.service;

import com.apexucl.bl.domain.MatchResult;

import java.util.ArrayList;
import java.util.List;

/**
 * Subject of the Observer pattern (Indirection / Low Coupling): the matchday
 * console publishes a confirmed result here and never calls the league table itself.
 */
public class MatchResultPublisher {

    private final List<MatchResultObserver> observers = new ArrayList<>();

    public void subscribe(MatchResultObserver observer) {
        if (observer != null && !observers.contains(observer)) {
            observers.add(observer);
        }
    }

    public void unsubscribe(MatchResultObserver observer) {
        observers.remove(observer);
    }

    /** UC-07 step 5.4: tells every observer, in subscription order. */
    public void notifyObservers(MatchResult result) {
        for (MatchResultObserver o : List.copyOf(observers)) {
            o.onResultConfirmed(result);
        }
    }

    public int getObserverCount() {
        return observers.size();
    }
}
