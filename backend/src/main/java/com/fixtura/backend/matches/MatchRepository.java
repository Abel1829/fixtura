package com.fixtura.backend.matches;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;

public interface MatchRepository extends JpaRepository<Match, Long> {

    List<Match> findByTournamentIdOrderByStartsAtAscIdAsc(Long tournamentId);

    List<Match> findByRefereeIdOrderByStartsAtAscIdAsc(Long refereeId);

    List<Match> findByTournamentIdAndStatus(Long tournamentId, MatchStatus status);

    List<Match> findByStatusInOrderByStartsAtAscIdAsc(Collection<MatchStatus> statuses);

    long countByTournamentIdAndStatusNot(Long tournamentId, MatchStatus status);

    // Is this referee already in another match that overlaps this period?
    @Query("""
            select count(m) > 0 from Match m
            where m.refereeId = :refereeId
              and m.id <> :matchId
              and m.startsAt < :until
              and m.endsAt > :from
            """)
    boolean refereeIsBusy(@Param("refereeId") Long refereeId,
                          @Param("matchId") Long matchId,
                          @Param("from") OffsetDateTime from,
                          @Param("until") OffsetDateTime until);

    // Is one of these pitches used by any match inside this period?
    @Query("""
            select count(m) > 0 from Match m
            where m.pitchId in :pitchIds
              and m.startsAt < :until
              and m.endsAt > :from
            """)
    boolean pitchesAreUsed(@Param("pitchIds") Collection<Long> pitchIds,
                           @Param("from") OffsetDateTime from,
                           @Param("until") OffsetDateTime until);
}
