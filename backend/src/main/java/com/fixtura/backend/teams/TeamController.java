package com.fixtura.backend.teams;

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

// The rule on the class is "organizer". The one method for team managers has its own rule,
// and a rule on a method wins over the rule on the class.
@RestController
@RequestMapping("/api/teams")
@PreAuthorize("hasRole('ORGANIZER')")
public class TeamController {

    private final TeamService teamService;

    public TeamController(TeamService teamService) {
        this.teamService = teamService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TeamResponse create(@AuthenticationPrincipal Jwt jwt, @RequestBody TeamRequest request) {
        return TeamResponse.from(teamService.create(userId(jwt), request.name(), request.managerId()));
    }

    @GetMapping
    public List<TeamResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return teamService.list(userId(jwt)).stream().map(TeamResponse::from).toList();
    }

    @GetMapping("/{id}")
    public TeamResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return TeamResponse.from(teamService.getForOrganizer(userId(jwt), id));
    }

    @PutMapping("/{id}")
    public TeamResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                               @RequestBody TeamRequest request) {
        return TeamResponse.from(teamService.update(userId(jwt), id, request.name(), request.managerId()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        teamService.delete(userId(jwt), id);
    }

    // The team of the logged-in team manager.
    @GetMapping("/mine")
    @PreAuthorize("hasRole('TEAM_MANAGER')")
    public TeamResponse mine(@AuthenticationPrincipal Jwt jwt) {
        return TeamResponse.from(teamService.getOfManager(userId(jwt)));
    }

    private Long userId(Jwt jwt) {
        return CurrentUser.from(jwt).id();
    }
}
