package com.fixtura.backend.tournaments;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TournamentPitchRepository extends JpaRepository<TournamentPitch, Long> {

    List<TournamentPitch> findByTournamentId(Long tournamentId);

    Optional<TournamentPitch> findByTournamentIdAndPitchId(Long tournamentId, Long pitchId);

    boolean existsByTournamentIdAndPitchId(Long tournamentId, Long pitchId);
}
