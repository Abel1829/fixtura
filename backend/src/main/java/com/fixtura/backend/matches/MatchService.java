package com.fixtura.backend.matches;

import com.fixtura.backend.identity.CurrentUser;
import com.fixtura.backend.identity.Role;
import com.fixtura.backend.identity.UserService;
import com.fixtura.backend.tournaments.TournamentService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

// Who may reach a match, which referee plays it, and the five statuses that a match goes through.
@Service
public class MatchService {

    private final MatchRepository matches;
    private final TournamentService tournamentService;
    private final UserService userService;
    private final MatchViewBuilder viewBuilder;

    public MatchService(MatchRepository matches, TournamentService tournamentService,
                        UserService userService, MatchViewBuilder viewBuilder) {
        this.matches = matches;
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
        match.advanceTo(target);

        // When the last match of the tournament is finished, the tournament is finished too.
        if (target == MatchStatus.FINISHED
                && matches.countByTournamentIdAndStatusNot(match.getTournamentId(), MatchStatus.FINISHED) == 0) {
            tournamentService.finish(match.getTournamentId());
        }
    }
}
