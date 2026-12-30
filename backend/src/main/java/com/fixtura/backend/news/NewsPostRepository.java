package com.fixtura.backend.news;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface NewsPostRepository extends JpaRepository<NewsPost, Long> {

    List<NewsPost> findByOrganizerIdOrderByCreatedAtDescIdDesc(Long organizerId);

    Optional<NewsPost> findByIdAndOrganizerId(Long id, Long organizerId);

    // For the public pages: the latest posts of everybody, or of one tournament.
    List<NewsPost> findTop50ByOrderByCreatedAtDescIdDesc();

    List<NewsPost> findTop50ByTournamentIdOrderByCreatedAtDescIdDesc(Long tournamentId);
}
