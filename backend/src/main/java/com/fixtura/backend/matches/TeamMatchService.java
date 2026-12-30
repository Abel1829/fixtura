package com.fixtura.backend.matches;

import com.fixtura.backend.teams.Team;
import com.fixtura.backend.teams.TeamService;
import com.fixtura.backend.tournaments.TournamentService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// The matches and results of the team that a team manager manages, in all its tournaments.
// The manager's team comes from the token, so a manager can never ask for the matches of another team.
@Service
public class TeamMatchService {

    private final TeamService teamService;
    private final TournamentService tournamentService;
    private final MatchRepository matches;
    private final MatchViewBuilder viewBuilder;
    private final MatchScoreService scoreService;

    public TeamMatchService(TeamService teamService, TournamentService tournamentService,
                            MatchRepository matches, MatchViewBuilder viewBuilder,
                            MatchScoreService scoreService) {
        this.teamService = teamService;
        this.tournamentService = tournamentService;
        this.matches = matches;
        this.viewBuilder = viewBuilder;
        this.scoreService = scoreService;
    }

    @Transactional(readOnly = true)
    public List<TeamMatch> matchesOfManager(Long managerId) {
        Team team = teamService.getOfManager(managerId);
        List<Long> entryIds = tournamentService.entryIdsOfTeam(team.getId());
        if (entryIds.isEmpty()) {
            return List.of();
        }
        List<Match> found = matches.findByHomeEntryIdInOrAwayEntryIdInOrderByStartsAtAscIdAsc(entryIds, entryIds);
        List<MatchView> views = viewBuilder.build(found);
        Map<Long, ScoreCalculator.Score> scores = scoreService.scoresOf(found);

        List<TeamMatch> result = new ArrayList<>();
        for (int i = 0; i < found.size(); i++) {
            ScoreCalculator.Score score = scores.get(found.get(i).getId());
            result.add(new TeamMatch(views.get(i), score.home(), score.away()));
        }
        return result;
    }
}
