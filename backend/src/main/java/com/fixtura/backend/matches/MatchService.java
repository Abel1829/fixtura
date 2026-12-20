package com.fixtura.backend.matches;

import com.fixtura.backend.identity.CurrentUser;
import com.fixtura.backend.identity.Role;
import com.fixtura.backend.identity.UserService;
import com.fixtura.backend.tournaments.EnteredTeam;
import com.fixtura.backend.tournaments.Tournament;
import com.fixtura.backend.tournaments.TournamentFormat;
import com.fixtura.backend.tournaments.TournamentService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

// Who may reach a match, which referee plays it, and the five statuses that a match goes through.
// At the end of a knockout match, the winner goes to the next match.
@Service
public class MatchService {

    static final int MAX_PENALTIES = 30;

    private final MatchRepository matches;
    private final MatchEventRepository events;
    private final TournamentService tournamentService;
    private final UserService userService;
    private final MatchViewBuilder viewBuilder;

    public MatchService(MatchRepository matches, MatchEventRepository events, TournamentService tournamentService,
                        UserService userService, MatchViewBuilder viewBuilder) {
        this.matches = matches;
        this.events = events;
        this.tournamentService = tournamentService;
        this.userService = userService;
        this.viewBuilder = viewBuilder;
    }

    // The organizer of the tournament, and the referee of the match, can reach it. Nobody else finds it.
    @Transactional(readOnly = true)
    public Match getForUser(CurrentUser user, Long matchId) {
        Match match = matches.findById(matchId).orElseThrow(MatchNotFoundException::new);

        boolean allowed = switch (user.role()) {
            case ORGANIZER -> tournamentService.getById(match.getTournamentId()).getOrganizerId().equals(user.id());
            case REFEREE -> user.id().equals(match.getRefereeId());
            default -> false;
        };
        if (!allowed) {
            throw new MatchNotFoundException();
        }
        return match;
    }

    // Only the referee of the match can use this. The organizer does not take part in the results.
    @Transactional(readOnly = true)
    public Match getForReferee(CurrentUser user, Long matchId) {
        if (user.role() != Role.REFEREE) {
            throw new MatchNotFoundException();
        }
        return getForUser(user, matchId);
    }

    @Transactional
    public MatchView assignReferee(Long organizerId, Long matchId, Long refereeId) {
        Match match = getForUser(new CurrentUser(organizerId, Role.ORGANIZER), matchId);
        if (match.getStatus() != MatchStatus.SCHEDULED) {
            throw new InvalidMatchStateException("The match has started, so its referee cannot change");
        }
        if (refereeId == null) {
            throw new InvalidMatchException("The referee is missing");
        }

        boolean validReferee = userService.findById(refereeId)
                .filter(user -> user.getRole() == Role.REFEREE)
                .filter(user -> organizerId.equals(user.getOrganizerId()))
                .isPresent();
        if (!validReferee) {
            throw new InvalidMatchException("The referee does not exist or does not belong to you");
        }
        if (matches.refereeIsBusy(refereeId, match.getId(), match.getStartsAt(), match.getEndsAt())) {
            throw new RefereeBusyException();
        }

        match.assignReferee(refereeId);
        return viewBuilder.build(List.of(match)).get(0);
    }

    @Transactional(readOnly = true)
    public List<MatchView> listForReferee(Long refereeId) {
        return viewBuilder.build(matches.findByRefereeIdOrderByStartsAtAscIdAsc(refereeId));
    }

    // The score of a match, counted from its goals. A match without both teams has no score yet.
    @Transactional(readOnly = true)
    public ScoreCalculator.Score scoreOf(Match match) {
        if (match.getHomeEntryId() == null || match.getAwayEntryId() == null) {
            return new ScoreCalculator.Score(0, 0);
        }
        List<EnteredTeam> teams = tournamentService.entriesOfTournament(match.getTournamentId());
        Long homeTeamId = teamOfEntry(teams, match.getHomeEntryId());
        Long awayTeamId = teamOfEntry(teams, match.getAwayEntryId());

        List<ScoreCalculator.ScoringEvent> scoring = events
                .findByMatchIdOrderByMinuteAscAddedMinuteAscIdAsc(match.getId()).stream()
                .map(event -> new ScoreCalculator.ScoringEvent(event.getEventType(), event.getTeamId()))
                .toList();
        return ScoreCalculator.calculate(homeTeamId, awayTeamId, scoring);
    }

    // The result of the penalty shoot-out. It is recorded after the second half, and before the match ends.
    // It can be given again, as long as the match has not ended.
    @Transactional
    public void recordPenalties(CurrentUser referee, Long matchId, Integer homePenalties, Integer awayPenalties) {
        Match match = getForReferee(referee, matchId);
        Tournament tournament = tournamentService.getById(match.getTournamentId());

        if (tournament.getFormat() != TournamentFormat.KNOCKOUT) {
            throw new InvalidMatchException("Only a knockout match has a penalty shoot-out");
        }
        if (match.getStatus() != MatchStatus.SECOND_HALF) {
            throw new InvalidMatchStateException("The penalty shoot-out is recorded in the second half, before the match ends");
        }
        ScoreCalculator.Score score = scoreOf(match);
        if (score.home() != score.away()) {
            throw new InvalidMatchStateException("The match is not level, so there is no penalty shoot-out");
        }
        boolean valid = homePenalties != null && awayPenalties != null
                && homePenalties >= 0 && homePenalties <= MAX_PENALTIES
                && awayPenalties >= 0 && awayPenalties <= MAX_PENALTIES
                && !homePenalties.equals(awayPenalties);
        if (!valid) {
            throw new InvalidMatchException(
                    "A penalty shoot-out needs two different numbers between 0 and " + MAX_PENALTIES);
        }
        match.recordPenalties(homePenalties, awayPenalties);
    }

    // The referee moves the match to its next status. It has to be exactly the next one: no status
    // can be skipped, repeated or undone.
    @Transactional
    public void advance(CurrentUser referee, Long matchId, MatchStatus target) {
        Match match = getForReferee(referee, matchId);

        if (match.getHomeEntryId() == null || match.getAwayEntryId() == null) {
            throw new InvalidMatchStateException("The teams of this match are not known yet");
        }
        if (match.getStatus() == MatchStatus.FINISHED || match.getStatus().next() != target) {
            throw new InvalidMatchStateException(
                    "The match is " + match.getStatus() + ", so it cannot go to " + target);
        }

        if (target == MatchStatus.FINISHED) {
            Tournament tournament = tournamentService.getById(match.getTournamentId());
            if (tournament.getFormat() == TournamentFormat.KNOCKOUT) {
                sendTheWinnerToTheNextMatch(match);
            }
        }
        match.advanceTo(target);

        // When the last match of the tournament is finished, the tournament is finished too.
        // In a knockout this is the final, and its winner is the champion.
        if (target == MatchStatus.FINISHED
                && matches.countByTournamentIdAndStatusNot(match.getTournamentId(), MatchStatus.FINISHED) == 0) {
            tournamentService.finish(match.getTournamentId());
        }
    }

    // A knockout match has a winner. If the goals are level, the penalties decide, and they must be recorded first.
    private void sendTheWinnerToTheNextMatch(Match match) {
        ScoreCalculator.Score score = scoreOf(match);
        boolean level = score.home() == score.away();

        if (level && !match.hasPenalties()) {
            throw new InvalidMatchStateException(
                    "The match is level, so the penalty shoot-out must be recorded before it ends");
        }
        if (!level) {
            // Penalties that were recorded when the match was level do not count any more.
            match.recordPenalties(null, null);
        }

        MatchSide winner = KnockoutWinner.winner(score.home(), score.away(),
                match.getHomePenalties(), match.getAwayPenalties());
        Long winningEntry = winner == MatchSide.HOME ? match.getHomeEntryId() : match.getAwayEntryId();

        if (match.getNextMatchId() != null) {
            Match next = matches.findById(match.getNextMatchId()).orElseThrow(MatchNotFoundException::new);
            next.placeTeam(match.getNextMatchSlot(), winningEntry);
        }
    }

    private Long teamOfEntry(List<EnteredTeam> teams, Long entryId) {
        return teams.stream()
                .filter(team -> team.entryId().equals(entryId))
                .map(EnteredTeam::teamId)
                .findFirst()
                .orElseThrow(() -> new InvalidMatchException("The match has no team yet"));
    }
}
