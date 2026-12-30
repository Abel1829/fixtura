package com.fixtura.backend.matches;

// A match of a team manager's team, with its score. The score is counted from the goals, as everywhere.
public record TeamMatch(MatchView match, int homeScore, int awayScore) {
}
