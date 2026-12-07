package com.fixtura.backend.pitches;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PitchRepository extends JpaRepository<Pitch, Long> {

    List<Pitch> findByOwnerIdOrderByName(Long ownerId);

    // Looking up by id and owner together means that another organizer's pitch is simply not found.
    Optional<Pitch> findByIdAndOwnerId(Long id, Long ownerId);

    boolean existsByOwnerIdAndNameIgnoreCase(Long ownerId, String name);

    boolean existsByOwnerIdAndNameIgnoreCaseAndIdNot(Long ownerId, String name, Long id);
}
