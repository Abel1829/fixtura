package com.fixtura.backend.matches;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;

// Reads matches for the public pages. There is no check of who asks. The caller has already checked
// that the tournament may be seen.
@Service
public class MatchQueryService {

    private final MatchRepository matches;

    public MatchQueryService(MatchRepository matches) {
        this.matches = matches;
    }

    @Transactional(readOnly = true)
    public List<Match> ofTournament(Long tournamentId) {
        return matches.findByTournamentIdOrderByStartsAtAscIdAsc(tournamentId);
    }

    // The matches that are being played now: the first half, half-time and the second half.
    @Transactional(readOnly = true)
    public List<Match> inPlay() {
        return matches.findByStatusInOrderByStartsAtAscIdAsc(
                List.of(MatchStatus.FIRST_HALF, MatchStatus.HALF_TIME, MatchStatus.SECOND_HALF));
    }

    // The matches that start in a period, in all tournaments.
    @Transactional(readOnly = true)
    public List<Match> between(OffsetDateTime from, OffsetDateTime until) {
        return matches.findByStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAtAscIdAsc(from, until);
    }

    @Transactional(readOnly = true)
    public Match getById(Long matchId) {
        return matches.findById(matchId).orElseThrow(MatchNotFoundException::new);
    }
}
