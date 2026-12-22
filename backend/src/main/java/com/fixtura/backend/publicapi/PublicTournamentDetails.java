package com.fixtura.backend.publicapi;

import java.util.List;

public record PublicTournamentDetails(PublicTournament tournament, List<PublicTeam> teams, List<PublicPitch> pitches) {
}
