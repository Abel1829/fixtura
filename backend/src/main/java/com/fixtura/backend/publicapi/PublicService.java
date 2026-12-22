package com.fixtura.backend.publicapi;

import com.fixtura.backend.matches.Match;
import com.fixtura.backend.matches.MatchEventService;
import com.fixtura.backend.matches.MatchQueryService;
import com.fixtura.backend.matches.StandingsCalculator;
import com.fixtura.backend.matches.StandingsService;
import com.fixtura.backend.tournaments.InvalidTournamentException;
import com.fixtura.backend.tournaments.Tournament;
import com.fixtura.backend.tournaments.TournamentFormat;
import com.fixtura.backend.tournaments.TournamentNotFoundException;
import com.fixtura.backend.tournaments.TournamentService;
import com.fixtura.backend.tournaments.TournamentStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

// What spectators can see. Spectators do not log in, so this is the only part of the application that is open.
// A tournament is public as soon as it is not a draft any more. A draft does not exist for spectators.
@Service
public class PublicService {

    private final TournamentService tournamentService;
    private final MatchQueryService matchQuery;
    private final MatchEventService eventService;
    private final StandingsService standingsService;
    private final PublicMatchBuilder matchBuilder;

    public PublicService(TournamentService tournamentService, MatchQueryService matchQuery,
                         MatchEventService eventService, StandingsService standingsService,
                         PublicMatchBuilder matchBuilder) {
        this.tournamentService = tournamentService;
        this.matchQuery = matchQuery;
        this.eventService = eventService;
        this.standingsService = standingsService;
        this.matchBuilder = matchBuilder;
    }

    @Transactional(readOnly = true)
    public List<PublicTournament> tournaments() {
        return tournamentService.listPublic().stream().map(PublicTournament::from).toList();
    }

    @Transactional(readOnly = true)
    public PublicTournamentDetails tournament(Long tournamentId) {
        Tournament tournament = visible(tournamentId);
        List<PublicTeam> teams = tournamentService.entriesOfTournament(tournamentId).stream()
                .map(team -> new PublicTeam(team.entryId(), team.teamId(), team.teamName(), team.seed()))
                .toList();
        List<PublicPitch> pitches = tournamentService.pitchesOfTournament(tournamentId).stream()
                .map(pitch -> new PublicPitch(pitch.pitchId(), pitch.name(), pitch.locationName()))
                .toList();
        return new PublicTournamentDetails(PublicTournament.from(tournament), teams, pitches);
    }

    @Transactional(readOnly = true)
    public List<PublicMatch> matches(Long tournamentId) {
        visible(tournamentId);
        return matchBuilder.build(matchQuery.ofTournament(tournamentId));
    }

    @Transactional(readOnly = true)
    public List<StandingsCalculator.StandingRow> standings(Long tournamentId) {
        visible(tournamentId);
        return standingsService.standings(tournamentId);
    }

    // The matches of a knockout, grouped by round, with the names that spectators know.
    @Transactional(readOnly = true)
    public PublicBracket bracket(Long tournamentId) {
        Tournament tournament = visible(tournamentId);
        if (tournament.getFormat() != TournamentFormat.KNOCKOUT) {
            throw new InvalidTournamentException("Only a knockout has a bracket");
        }

        Map<Integer, List<PublicMatch>> byRound = new TreeMap<>();
        for (PublicMatch match : matches(tournamentId)) {
            byRound.computeIfAbsent(match.round(), round -> new ArrayList<>()).add(match);
        }
        int rounds = byRound.size();

        List<PublicRound> result = new ArrayList<>();
        byRound.forEach((round, list) -> result.add(new PublicRound(round, RoundNames.name(round, rounds), list)));
        return new PublicBracket(result);
    }

    @Transactional(readOnly = true)
    public PublicMatchDetails match(Long matchId) {
        Match match = matchQuery.getById(matchId);
        visible(match.getTournamentId());
        PublicMatch publicMatch = matchBuilder.build(List.of(match)).get(0);
        return new PublicMatchDetails(publicMatch, eventService.eventsOf(matchId));
    }

    // The matches that are being played now.
    @Transactional(readOnly = true)
    public List<PublicMatch> live() {
        return matchBuilder.build(matchQuery.inPlay());
    }

    // A draft tournament is not found, the same as a tournament that does not exist.
    private Tournament visible(Long tournamentId) {
        Tournament tournament = tournamentService.getById(tournamentId);
        if (tournament.getStatus() == TournamentStatus.DRAFT) {
            throw new TournamentNotFoundException();
        }
        return tournament;
    }
}
