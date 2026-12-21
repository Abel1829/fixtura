package com.fixtura.backend.matches;

import com.fixtura.backend.tournaments.EnteredTeam;
import com.fixtura.backend.tournaments.TournamentService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Counts the score of many matches at once. It reads the events of all the matches in one query
// and the teams of each tournament only once, so it is quick also for a whole league.
@Service
public class MatchScoreService {

    private final TournamentService tournamentService;
    private final MatchEventRepository events;

    public MatchScoreService(TournamentService tournamentService, MatchEventRepository events) {
        this.tournamentService = tournamentService;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public Map<Long, ScoreCalculator.Score> scoresOf(List<Match> matches) {
        Map<Long, ScoreCalculator.Score> scores = new HashMap<>();
        if (matches.isEmpty()) {
            return scores;
        }

        Map<Long, List<MatchEvent>> eventsOfMatch = new HashMap<>();
        List<Long> ids = matches.stream().map(Match::getId).toList();
        for (MatchEvent event : events.findByMatchIdIn(ids)) {
            eventsOfMatch.computeIfAbsent(event.getMatchId(), id -> new ArrayList<>()).add(event);
        }

        // For each tournament: which team is behind each entry.
        Map<Long, Map<Long, Long>> teamOfEntry = new HashMap<>();
        for (Match match : matches) {
            if (match.getHomeEntryId() == null || match.getAwayEntryId() == null) {
                // A match without both teams has no score yet.
                scores.put(match.getId(), new ScoreCalculator.Score(0, 0));
                continue;
            }
            Map<Long, Long> teams = teamOfEntry.computeIfAbsent(match.getTournamentId(), this::teamsOfTournament);
            List<ScoreCalculator.ScoringEvent> scoring = eventsOfMatch.getOrDefault(match.getId(), List.of()).stream()
                    .map(event -> new ScoreCalculator.ScoringEvent(event.getEventType(), event.getTeamId()))
                    .toList();
            scores.put(match.getId(), ScoreCalculator.calculate(
                    teams.get(match.getHomeEntryId()), teams.get(match.getAwayEntryId()), scoring));
        }
        return scores;
    }

    private Map<Long, Long> teamsOfTournament(Long tournamentId) {
        Map<Long, Long> teams = new HashMap<>();
        for (EnteredTeam team : tournamentService.entriesOfTournament(tournamentId)) {
            teams.put(team.entryId(), team.teamId());
        }
        return teams;
    }
}
