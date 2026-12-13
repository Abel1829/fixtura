package com.fixtura.backend.matches;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;

@Entity
@Table(name = "match_event")
public class MatchEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "match_id", nullable = false, updatable = false)
    private Long matchId;

    @Column(name = "team_id", nullable = false, updatable = false)
    private Long teamId;

    @Column(name = "player_id", nullable = false, updatable = false)
    private Long playerId;

    @Column(name = "other_player_id", updatable = false)
    private Long otherPlayerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, updatable = false)
    private EventType eventType;

    @Column(nullable = false, updatable = false)
    private int minute;

    @Column(name = "added_minute", nullable = false, updatable = false)
    private int addedMinute;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected MatchEvent() {
    }

    public MatchEvent(Long matchId, Long teamId, Long playerId, Long otherPlayerId, EventType eventType,
                      int minute, int addedMinute) {
        this.matchId = matchId;
        this.teamId = teamId;
        this.playerId = playerId;
        this.otherPlayerId = otherPlayerId;
        this.eventType = eventType;
        this.minute = minute;
        this.addedMinute = addedMinute;
        this.createdAt = OffsetDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Long getMatchId() {
        return matchId;
    }

    public Long getTeamId() {
        return teamId;
    }

    public Long getPlayerId() {
        return playerId;
    }

    public Long getOtherPlayerId() {
        return otherPlayerId;
    }

    public EventType getEventType() {
        return eventType;
    }

    public int getMinute() {
        return minute;
    }

    public int getAddedMinute() {
        return addedMinute;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
