package com.fixtura.backend.matches;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;

public interface MatchRepository extends JpaRepository<Match, Long> {

    List<Match> findByTournamentIdOrderByStartsAtAscIdAsc(Long tournamentId);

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
