package com.fixtura.backend.matches;

import com.fixtura.backend.tournaments.EnteredTeam;
import com.fixtura.backend.tournaments.InvalidTournamentException;
import com.fixtura.backend.tournaments.Tournament;
import com.fixtura.backend.tournaments.TournamentFormat;
import com.fixtura.backend.tournaments.TournamentService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// The league table. It is counted from the finished matches every time it is asked for,
// so it is always right and nobody can change it by hand.
@Service
public class StandingsService {

    private final TournamentService tournamentService;
    private final MatchRepository matches;
    private final MatchEventRepository events;

    public StandingsService(TournamentService tournamentService, MatchRepository matches,
                            MatchEventRepository events) {
        this.tournamentService = tournamentService;
        this.matches = matches;
        this.events = events;
    }

    // For the organizer of the tournament.
    @Transactional(readOnly = true)
    public List<StandingsCalculator.StandingRow> forOrganizer(Long organizerId, Long tournamentId) {
        tournamentService.get(organizerId, tournamentId);
        return standings(tournamentId);
    }

    // There is no check of who asks. The caller has already checked who may see the tournament.
    @Transactional(readOnly = true)
    public List<StandingsCalculator.StandingRow> standings(Long tournamentId) {
        Tournament tournament = tournamentService.getById(tournamentId);
        if (tournament.getFormat() != TournamentFormat.LEAGUE) {
            throw new InvalidTournamentException("Only a league has a table");
        }

        List<EnteredTeam> entered = tournamentService.entriesOfTournament(tournamentId);
        Map<Long, EnteredTeam> teamOfEntry = new HashMap<>();
        entered.forEach(team -> teamOfEntry.put(team.entryId(), team));

        List<Match> finished = matches.findByTournamentIdAndStatus(tournamentId, MatchStatus.FINISHED);
        Map<Long, List<MatchEvent>> eventsOfMatch = new HashMap<>();
        if (!finished.isEmpty()) {
            List<Long> ids = finished.stream().map(Match::getId).toList();
            for (MatchEvent event : events.findByMatchIdIn(ids)) {
                eventsOfMatch.computeIfAbsent(event.getMatchId(), id -> new ArrayList<>()).add(event);
            }
        }

        List<StandingsCalculator.MatchResult> results = new ArrayList<>();
        for (Match match : finished) {
            Long homeTeamId = teamOfEntry.get(match.getHomeEntryId()).teamId();
            Long awayTeamId = teamOfEntry.get(match.getAwayEntryId()).teamId();
            List<ScoreCalculator.ScoringEvent> scoring = eventsOfMatch.getOrDefault(match.getId(), List.of()).stream()
                    .map(event -> new ScoreCalculator.ScoringEvent(event.getEventType(), event.getTeamId()))
                    .toList();
            ScoreCalculator.Score score = ScoreCalculator.calculate(homeTeamId, awayTeamId, scoring);
            results.add(new StandingsCalculator.MatchResult(
                    match.getHomeEntryId(), match.getAwayEntryId(), score.home(), score.away()));
        }

        List<StandingsCalculator.TeamEntry> teams = entered.stream()
                .map(team -> new StandingsCalculator.TeamEntry(team.entryId(), team.teamId(), team.teamName()))
                .toList();
        return StandingsCalculator.calculate(teams, results);
    }
}
