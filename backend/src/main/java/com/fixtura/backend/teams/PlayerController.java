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

// Two roles share these addresses. The role rule lets both in, and the service
// then decides which teams each of them may reach.
@RestController
@RequestMapping("/api/teams/{teamId}/players")
@PreAuthorize("hasAnyRole('ORGANIZER', 'TEAM_MANAGER')")
public class PlayerController {

    private final PlayerService playerService;

    public PlayerController(PlayerService playerService) {
        this.playerService = playerService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PlayerResponse add(@AuthenticationPrincipal Jwt jwt, @PathVariable Long teamId,
                              @RequestBody PlayerRequest request) {
        return PlayerResponse.from(
                playerService.add(CurrentUser.from(jwt), teamId, request.fullName(), request.shirtNumber()));
    }

    @GetMapping
    public List<PlayerResponse> list(@AuthenticationPrincipal Jwt jwt, @PathVariable Long teamId) {
        return playerService.list(CurrentUser.from(jwt), teamId).stream().map(PlayerResponse::from).toList();
    }

    @PutMapping("/{playerId}")
    public PlayerResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long teamId,
                                 @PathVariable Long playerId, @RequestBody PlayerRequest request) {
        return PlayerResponse.from(playerService.update(
                CurrentUser.from(jwt), teamId, playerId, request.fullName(), request.shirtNumber()));
    }

    @DeleteMapping("/{playerId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long teamId, @PathVariable Long playerId) {
        playerService.delete(CurrentUser.from(jwt), teamId, playerId);
    }
}
