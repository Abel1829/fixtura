package com.fixtura.backend.matches;

import com.fixtura.backend.identity.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// The rule on the class is "referee", because the referee plays the match. The organizer assigns the
// referee and can look at the match, and these two methods have their own rules.
@RestController
@RequestMapping("/api")
@PreAuthorize("hasRole('REFEREE')")
public class LiveMatchController {

    private final MatchService matchService;
    private final MatchEventService eventService;
    private final SquadService squadService;

    public LiveMatchController(MatchService matchService, MatchEventService eventService,
                               SquadService squadService) {
        this.matchService = matchService;
        this.eventService = eventService;
        this.squadService = squadService;
    }

    @PutMapping("/matches/{matchId}/referee")
    @PreAuthorize("hasRole('ORGANIZER')")
    public MatchView assignReferee(@AuthenticationPrincipal Jwt jwt, @PathVariable Long matchId,
                                   @RequestBody RefereeRequest request) {
        return matchService.assignReferee(CurrentUser.from(jwt).id(), matchId, request.refereeId());
    }

    // The matches of the logged-in referee.
    @GetMapping("/referee/matches")
    public List<MatchView> myMatches(@AuthenticationPrincipal Jwt jwt) {
        return matchService.listForReferee(CurrentUser.from(jwt).id());
    }

    @GetMapping("/matches/{matchId}")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'REFEREE')")
    public MatchDetails details(@AuthenticationPrincipal Jwt jwt, @PathVariable Long matchId) {
        return eventService.details(CurrentUser.from(jwt), matchId);
    }

    // The players of the two teams, so that the referee can choose who a goal or a card is for.
    @GetMapping("/matches/{matchId}/squads")
    public MatchSquads squads(@AuthenticationPrincipal Jwt jwt, @PathVariable Long matchId) {
        return squadService.squadsOf(CurrentUser.from(jwt), matchId);
    }

    @PostMapping("/matches/{matchId}/start")
    public MatchDetails start(@AuthenticationPrincipal Jwt jwt, @PathVariable Long matchId) {
        return advance(jwt, matchId, MatchStatus.FIRST_HALF);
    }

    @PostMapping("/matches/{matchId}/half-time")
    public MatchDetails halfTime(@AuthenticationPrincipal Jwt jwt, @PathVariable Long matchId) {
        return advance(jwt, matchId, MatchStatus.HALF_TIME);
    }

    @PostMapping("/matches/{matchId}/second-half")
    public MatchDetails secondHalf(@AuthenticationPrincipal Jwt jwt, @PathVariable Long matchId) {
        return advance(jwt, matchId, MatchStatus.SECOND_HALF);
    }

    @PostMapping("/matches/{matchId}/end")
    public MatchDetails end(@AuthenticationPrincipal Jwt jwt, @PathVariable Long matchId) {
        return advance(jwt, matchId, MatchStatus.FINISHED);
    }

    // The result of the penalty shoot-out of a knockout match that is level. It is recorded before the match ends.
    @PutMapping("/matches/{matchId}/penalties")
    public MatchDetails penalties(@AuthenticationPrincipal Jwt jwt, @PathVariable Long matchId,
                                  @RequestBody PenaltiesRequest request) {
        CurrentUser referee = CurrentUser.from(jwt);
        matchService.recordPenalties(referee, matchId, request.homePenalties(), request.awayPenalties());
        return eventService.details(referee, matchId);
    }

    @PostMapping("/matches/{matchId}/events")
    @ResponseStatus(HttpStatus.CREATED)
    public MatchDetails record(@AuthenticationPrincipal Jwt jwt, @PathVariable Long matchId,
                               @RequestBody EventRequest request) {
        CurrentUser referee = CurrentUser.from(jwt);
        eventService.record(referee, matchId, request);
        return eventService.details(referee, matchId);
    }

    @DeleteMapping("/matches/{matchId}/events/{eventId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal Jwt jwt, @PathVariable Long matchId, @PathVariable Long eventId) {
        eventService.remove(CurrentUser.from(jwt), matchId, eventId);
    }

    private MatchDetails advance(Jwt jwt, Long matchId, MatchStatus target) {
        CurrentUser referee = CurrentUser.from(jwt);
        matchService.advance(referee, matchId, target);
        return eventService.details(referee, matchId);
    }
}
