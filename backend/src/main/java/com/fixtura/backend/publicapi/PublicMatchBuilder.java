package com.fixtura.backend.publicapi;

import com.fixtura.backend.matches.Match;
import com.fixtura.backend.matches.MatchScoreService;
import com.fixtura.backend.matches.ScoreCalculator;
import com.fixtura.backend.tournaments.ChosenPitch;
import com.fixtura.backend.tournaments.EnteredTeam;
import com.fixtura.backend.tournaments.TournamentService;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Turns matches into public matches, with the names of the teams, the pitch and the tournament, and the score.
// The names of one tournament are looked up only once, and the scores of all the matches in one go.
@Component
public class PublicMatchBuilder {

    private final TournamentService tournamentService;
    private final MatchScoreService scoreService;

    public PublicMatchBuilder(TournamentService tournamentService, MatchScoreService scoreService) {
        this.tournamentService = tournamentService;
        this.scoreService = scoreService;
    }

    public List<PublicMatch> build(List<Match> matches) {
        Map<Long, ScoreCalculator.Score> scores = scoreService.scoresOf(matches);

        Map<Long, String> tournamentNames = new HashMap<>();
        Map<Long, Map<Long, String>> teamNames = new HashMap<>();
        Map<Long, Map<Long, ChosenPitch>> pitches = new HashMap<>();
        for (Match match : matches) {
            Long tournamentId = match.getTournamentId();
            if (tournamentNames.containsKey(tournamentId)) {
                continue;
            }
            tournamentNames.put(tournamentId, tournamentService.getById(tournamentId).getName());

            Map<Long, String> teams = new HashMap<>();
            for (EnteredTeam team : tournamentService.entriesOfTournament(tournamentId)) {
                teams.put(team.entryId(), team.teamName());
            }
            teamNames.put(tournamentId, teams);

            Map<Long, ChosenPitch> chosen = new HashMap<>();
            for (ChosenPitch pitch : tournamentService.pitchesOfTournament(tournamentId)) {
                chosen.put(pitch.pitchId(), pitch);
            }
            pitches.put(tournamentId, chosen);
        }

        return matches.stream().map(match -> {
            Long tournamentId = match.getTournamentId();
            ChosenPitch pitch = pitches.get(tournamentId).get(match.getPitchId());
            ScoreCalculator.Score score = scores.get(match.getId());
            return new PublicMatch(
                    match.getId(), tournamentId, tournamentNames.get(tournamentId), match.getRoundNumber(),
                    match.getStartsAt(), match.getEndsAt(),
                    pitch == null ? null : pitch.name(), pitch == null ? null : pitch.locationName(),
                    match.getHomeEntryId(), teamNames.get(tournamentId).get(match.getHomeEntryId()),
                    match.getAwayEntryId(), teamNames.get(tournamentId).get(match.getAwayEntryId()),
                    match.getStatus().name(), score.home(), score.away(),
                    match.getHomePenalties(), match.getAwayPenalties(),
                    match.getNextMatchId(),
                    match.getNextMatchSlot() == null ? null : match.getNextMatchSlot().name());
        }).toList();
    }
}
