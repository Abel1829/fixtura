package com.fixtura.backend.matches;

import com.fixtura.backend.identity.CurrentUser;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// The matches of the logged-in team manager's team. Only a team manager may use it.
@RestController
@RequestMapping("/api/team-manager")
@PreAuthorize("hasRole('TEAM_MANAGER')")
public class TeamMatchController {

    private final TeamMatchService service;

    public TeamMatchController(TeamMatchService service) {
        this.service = service;
    }

    @GetMapping("/matches")
    public List<TeamMatch> matches(@AuthenticationPrincipal Jwt jwt) {
        return service.matchesOfManager(CurrentUser.from(jwt).id());
    }
}
