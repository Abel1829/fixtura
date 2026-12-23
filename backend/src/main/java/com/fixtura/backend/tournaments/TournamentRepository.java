package com.fixtura.backend.tournaments;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TournamentRepository extends JpaRepository<Tournament, Long> {

    List<Tournament> findByOrganizerIdOrderByName(Long organizerId);

    List<Tournament> findByStatusNotOrderByFirstKickoffDesc(TournamentStatus status);

    Optional<Tournament> findByIdAndOrganizerId(Long id, Long organizerId);

    boolean existsByOrganizerIdAndNameIgnoreCase(Long organizerId, String name);

    boolean existsByOrganizerIdAndNameIgnoreCaseAndIdNot(Long organizerId, String name, Long id);
}
