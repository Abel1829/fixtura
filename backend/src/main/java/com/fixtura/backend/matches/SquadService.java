package com.fixtura.backend.matches;

import com.fixtura.backend.identity.CurrentUser;
import com.fixtura.backend.teams.PlayerService;
import com.fixtura.backend.tournaments.EnteredTeam;
import com.fixtura.backend.tournaments.TournamentService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

// Shows the referee of a match the players of both teams. Nobody else can ask for them:
// the organizer, another referee and a team manager do not find the match through this path.
@Service
public class SquadService {

    private final MatchService matchService;
    private final TournamentService tournamentService;
    private final PlayerService playerService;

    public SquadService(MatchService matchService, TournamentService tournamentService,
                        PlayerService playerService) {
        this.matchService = matchService;
        this.tournamentService = tournamentService;
        this.playerService = playerService;
    }

    @Transactional(readOnly = true)
    public MatchSquads squadsOf(CurrentUser referee, Long matchId) {
        Match match = matchService.getForReferee(referee, matchId);
        if (match.getHomeEntryId() == null || match.getAwayEntryId() == null) {
            throw new InvalidMatchStateException("The teams of this match are not known yet");
        }
        List<EnteredTeam> teams = tournamentService.entriesOfTournament(match.getTournamentId());
        return new MatchSquads(squadOf(teams, match.getHomeEntryId()), squadOf(teams, match.getAwayEntryId()));
    }

    private MatchSquads.Squad squadOf(List<EnteredTeam> teams, Long entryId) {
        EnteredTeam team = teams.stream()
                .filter(entered -> entered.entryId().equals(entryId))
                .findFirst()
                .orElseThrow(() -> new InvalidMatchException("The match has no team yet"));
        List<MatchSquads.SquadPlayer> players = playerService.playersOfTeam(team.teamId()).stream()
                .map(player -> new MatchSquads.SquadPlayer(player.getId(), player.getFullName(), player.getShirtNumber()))
                .toList();
        return new MatchSquads.Squad(team.teamId(), team.teamName(), players);
    }
}
