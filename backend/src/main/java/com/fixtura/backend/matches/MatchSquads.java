package com.fixtura.backend.matches;

import java.util.List;

// The players of the two teams of a match. The referee chooses among them when recording an event.
public record MatchSquads(Squad home, Squad away) {

    public record Squad(Long teamId, String teamName, List<SquadPlayer> players) {
    }

    public record SquadPlayer(Long id, String fullName, int shirtNumber) {
    }
}
