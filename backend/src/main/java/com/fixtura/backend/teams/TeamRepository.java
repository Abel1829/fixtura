package com.fixtura.backend.teams;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TeamRepository extends JpaRepository<Team, Long> {

    List<Team> findByOwnerIdOrderByName(Long ownerId);

    // Looking up by id together with the owner, or together with the manager,
    // means that a team of somebody else is simply not found.
    Optional<Team> findByIdAndOwnerId(Long id, Long ownerId);

    Optional<Team> findByIdAndManagerId(Long id, Long managerId);

    Optional<Team> findByManagerId(Long managerId);

    boolean existsByOwnerIdAndNameIgnoreCase(Long ownerId, String name);

    boolean existsByOwnerIdAndNameIgnoreCaseAndIdNot(Long ownerId, String name, Long id);

    boolean existsByManagerId(Long managerId);

    boolean existsByManagerIdAndIdNot(Long managerId, Long id);
}
