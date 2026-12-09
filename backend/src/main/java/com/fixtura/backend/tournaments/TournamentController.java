package com.fixtura.backend.tournaments;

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

@RestController
@RequestMapping("/api/tournaments")
@PreAuthorize("hasRole('ORGANIZER')")
public class TournamentController {

    private final TournamentService service;

    public TournamentController(TournamentService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TournamentResponse create(@AuthenticationPrincipal Jwt jwt, @RequestBody TournamentRequest request) {
        return TournamentResponse.from(service.create(organizerId(jwt), request));
    }

    @GetMapping
    public List<TournamentResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return service.list(organizerId(jwt)).stream().map(TournamentResponse::from).toList();
    }

    @GetMapping("/{id}")
    public TournamentResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return TournamentResponse.from(service.get(organizerId(jwt), id));
    }

    @PutMapping("/{id}")
    public TournamentResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                     @RequestBody TournamentRequest request) {
        return TournamentResponse.from(service.update(organizerId(jwt), id, request));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        service.delete(organizerId(jwt), id);
    }

    // ---------- the pitches of a tournament ----------

    @PostMapping("/{id}/pitches")
    @ResponseStatus(HttpStatus.CREATED)
    public List<ChosenPitch> choosePitch(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                         @RequestBody PitchChoiceRequest request) {
        service.choosePitch(organizerId(jwt), id, request.pitchId());
        return service.listPitches(organizerId(jwt), id);
    }

    @GetMapping("/{id}/pitches")
    public List<ChosenPitch> listPitches(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return service.listPitches(organizerId(jwt), id);
    }

    @DeleteMapping("/{id}/pitches/{pitchId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removePitch(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id, @PathVariable Long pitchId) {
        service.removePitch(organizerId(jwt), id, pitchId);
    }

    // ---------- the teams of a tournament ----------

    @PostMapping("/{id}/entries")
    @ResponseStatus(HttpStatus.CREATED)
    public List<EnteredTeam> enterTeam(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                       @RequestBody EntryRequest request) {
        service.enterTeam(organizerId(jwt), id, request.teamId(), request.seed());
        return service.listEntries(organizerId(jwt), id);
    }

    @GetMapping("/{id}/entries")
    public List<EnteredTeam> listEntries(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return service.listEntries(organizerId(jwt), id);
    }

    @DeleteMapping("/{id}/entries/{entryId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeEntry(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id, @PathVariable Long entryId) {
        service.removeEntry(organizerId(jwt), id, entryId);
    }

    private Long organizerId(Jwt jwt) {
        return CurrentUser.from(jwt).id();
    }
}
