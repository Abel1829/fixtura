package com.fixtura.backend.publicapi;

import com.fixtura.backend.matches.StandingsCalculator;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.List;

// The addresses for spectators. They only read, and they need no login (see the security configuration).
// An answer may be kept for a few seconds by the browser and by any server in between, so that many
// spectators asking at the same time do not each cost a query. This is how the live pages stay quick.
@RestController
@RequestMapping("/api/public")
public class PublicController {

    private static final CacheControl SHORT_CACHE = CacheControl.maxAge(Duration.ofSeconds(3)).cachePublic();

    private final PublicService service;

    public PublicController(PublicService service) {
        this.service = service;
    }

    @GetMapping("/tournaments")
    public ResponseEntity<List<PublicTournament>> tournaments() {
        return cached(service.tournaments());
    }

    @GetMapping("/tournaments/{tournamentId}")
    public ResponseEntity<PublicTournamentDetails> tournament(@PathVariable Long tournamentId) {
        return cached(service.tournament(tournamentId));
    }

    @GetMapping("/tournaments/{tournamentId}/matches")
    public ResponseEntity<List<PublicMatch>> matches(@PathVariable Long tournamentId) {
        return cached(service.matches(tournamentId));
    }

    @GetMapping("/tournaments/{tournamentId}/standings")
    public ResponseEntity<List<StandingsCalculator.StandingRow>> standings(@PathVariable Long tournamentId) {
        return cached(service.standings(tournamentId));
    }

    @GetMapping("/tournaments/{tournamentId}/bracket")
    public ResponseEntity<PublicBracket> bracket(@PathVariable Long tournamentId) {
        return cached(service.bracket(tournamentId));
    }

    @GetMapping("/matches/{matchId}")
    public ResponseEntity<PublicMatchDetails> match(@PathVariable Long matchId) {
        return cached(service.match(matchId));
    }

    // The matches that are being played now, in all tournaments.
    @GetMapping("/live")
    public ResponseEntity<List<PublicMatch>> live() {
        return cached(service.live());
    }

    private <T> ResponseEntity<T> cached(T body) {
        return ResponseEntity.ok().cacheControl(SHORT_CACHE).body(body);
    }
}
