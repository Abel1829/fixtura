package com.fixtura.backend.pitches;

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

// The rule is on the class, so every method of the controller, also a future one, needs an organizer.
@RestController
@RequestMapping("/api/pitches")
@PreAuthorize("hasRole('ORGANIZER')")
public class PitchController {

    private final PitchService pitchService;

    public PitchController(PitchService pitchService) {
        this.pitchService = pitchService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PitchResponse create(@AuthenticationPrincipal Jwt jwt, @RequestBody PitchRequest request) {
        return PitchResponse.from(pitchService.create(ownerId(jwt), request.name(), request.locationName()));
    }

    @GetMapping
    public List<PitchResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return pitchService.list(ownerId(jwt)).stream().map(PitchResponse::from).toList();
    }

    @GetMapping("/{id}")
    public PitchResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return PitchResponse.from(pitchService.get(ownerId(jwt), id));
    }

    @PutMapping("/{id}")
    public PitchResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                @RequestBody PitchRequest request) {
        return PitchResponse.from(pitchService.update(ownerId(jwt), id, request.name(), request.locationName()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        pitchService.delete(ownerId(jwt), id);
    }

    // The owner always comes from the signed token and never from the request.
    private Long ownerId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
