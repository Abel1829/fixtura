package com.fixtura.backend.matches;

import java.util.List;

// A match with its score and its events. The score is counted from the goals every time.
public record MatchDetails(MatchView match, int homeScore, int awayScore, List<EventView> events) {
}
