package com.fixtura.backend.matches;

import com.fixtura.backend.identity.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/tournaments/{tournamentId}")
@PreAuthorize("hasRole('ORGANIZER')")
public class MatchController {

    private final ScheduleService scheduleService;
    private final StandingsService standingsService;

    public MatchController(ScheduleService scheduleService, StandingsService standingsService) {
        this.scheduleService = scheduleService;
        this.standingsService = standingsService;
    }

    // Makes the schedule and starts the tournament. It can only be done once.
    @PostMapping("/schedule")
    @ResponseStatus(HttpStatus.CREATED)
    public List<MatchView> generate(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tournamentId) {
        return scheduleService.generate(CurrentUser.from(jwt).id(), tournamentId);
    }

    @GetMapping("/matches")
    public List<MatchView> list(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tournamentId) {
        return scheduleService.list(CurrentUser.from(jwt).id(), tournamentId);
    }

    // The league table, counted from the finished matches.
    @GetMapping("/standings")
    public List<StandingsCalculator.StandingRow> standings(@AuthenticationPrincipal Jwt jwt,
                                                           @PathVariable Long tournamentId) {
        return standingsService.forOrganizer(CurrentUser.from(jwt).id(), tournamentId);
    }
}
