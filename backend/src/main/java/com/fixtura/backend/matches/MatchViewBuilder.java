package com.fixtura.backend.matches;

import com.fixtura.backend.tournaments.ChosenPitch;
import com.fixtura.backend.tournaments.EnteredTeam;
import com.fixtura.backend.tournaments.TournamentService;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Turns matches into views with the names of the teams and the pitch.
// The names of one tournament are looked up only once, also when many matches are shown.
@Component
public class MatchViewBuilder {

    private final TournamentService tournamentService;

    public MatchViewBuilder(TournamentService tournamentService) {
        this.tournamentService = tournamentService;
    }

    public List<MatchView> build(List<Match> matches) {
        Map<Long, Map<Long, String>> teamNames = new HashMap<>();
        Map<Long, Map<Long, String>> pitchNames = new HashMap<>();

        for (Match match : matches) {
            Long tournamentId = match.getTournamentId();
            if (!teamNames.containsKey(tournamentId)) {
                Map<Long, String> teams = new HashMap<>();
                for (EnteredTeam team : tournamentService.entriesOfTournament(tournamentId)) {
                    teams.put(team.entryId(), team.teamName());
                }
                teamNames.put(tournamentId, teams);

                Map<Long, String> pitches = new HashMap<>();
                for (ChosenPitch pitch : tournamentService.pitchesOfTournament(tournamentId)) {
                    pitches.put(pitch.pitchId(), pitch.name());
                }
                pitchNames.put(tournamentId, pitches);
            }
        }

        return matches.stream()
                .map(match -> new MatchView(
                        match.getId(), match.getRoundNumber(), match.getStartsAt(), match.getEndsAt(),
                        match.getPitchId(), pitchNames.get(match.getTournamentId()).get(match.getPitchId()),
                        match.getHomeEntryId(), teamNames.get(match.getTournamentId()).get(match.getHomeEntryId()),
                        match.getAwayEntryId(), teamNames.get(match.getTournamentId()).get(match.getAwayEntryId()),
                        match.getStatus().name(), match.getRefereeId(),
                        match.getNextMatchId(), match.getNextMatchSlot() == null ? null : match.getNextMatchSlot().name(),
                        match.getHomePenalties(), match.getAwayPenalties()))
                .toList();
    }
}
