package com.fixtura.backend.tournaments;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface EntryRepository extends JpaRepository<Entry, Long> {

    List<Entry> findByTournamentIdOrderBySeed(Long tournamentId);

    Optional<Entry> findByIdAndTournamentId(Long id, Long tournamentId);

    List<Entry> findByTeamId(Long teamId);

    boolean existsByTournamentIdAndTeamId(Long tournamentId, Long teamId);

    boolean existsByTournamentIdAndSeed(Long tournamentId, int seed);

    @Query("select coalesce(max(e.seed), 0) from Entry e where e.tournamentId = :tournamentId")
    int highestSeed(@Param("tournamentId") Long tournamentId);

    // A team can only play in one unfinished tournament at a time.
    @Query("""
            select count(e) > 0 from Entry e, Tournament t
            where e.tournamentId = t.id
              and e.teamId = :teamId
              and t.id <> :tournamentId
              and t.status <> :finished
            """)
    boolean teamIsInAnotherUnfinishedTournament(@Param("teamId") Long teamId,
                                                @Param("tournamentId") Long tournamentId,
                                                @Param("finished") TournamentStatus finished);
}
