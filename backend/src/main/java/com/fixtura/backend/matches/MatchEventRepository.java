package com.fixtura.backend.matches;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MatchEventRepository extends JpaRepository<MatchEvent, Long> {

    List<MatchEvent> findByMatchIdOrderByMinuteAscAddedMinuteAscIdAsc(Long matchId);

    Optional<MatchEvent> findByIdAndMatchId(Long id, Long matchId);

    boolean existsByMatchIdAndPlayerIdAndEventType(Long matchId, Long playerId, EventType eventType);
}
