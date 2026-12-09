package com.fixtura.backend.tournaments;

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
@Table(name = "tournament")
public class Tournament {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organizer_id", nullable = false, updatable = false)
    private Long organizerId;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TournamentFormat format;

    @Column(name = "double_round", nullable = false)
    private boolean doubleRound;

    @Column(name = "first_kickoff", nullable = false)
    private OffsetDateTime firstKickoff;

    @Column(name = "match_minutes", nullable = false)
    private int matchMinutes;

    @Column(name = "break_minutes", nullable = false)
    private int breakMinutes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TournamentStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected Tournament() {
    }

    public Tournament(Long organizerId, String name, TournamentFormat format, boolean doubleRound,
                      OffsetDateTime firstKickoff, int matchMinutes, int breakMinutes) {
        this.organizerId = organizerId;
        this.name = name;
        this.format = format;
        this.doubleRound = doubleRound;
        this.firstKickoff = firstKickoff;
        this.matchMinutes = matchMinutes;
        this.breakMinutes = breakMinutes;
        this.status = TournamentStatus.DRAFT;
        this.createdAt = OffsetDateTime.now();
    }

    public void change(String name, TournamentFormat format, boolean doubleRound,
                       OffsetDateTime firstKickoff, int matchMinutes, int breakMinutes) {
        this.name = name;
        this.format = format;
        this.doubleRound = doubleRound;
        this.firstKickoff = firstKickoff;
        this.matchMinutes = matchMinutes;
        this.breakMinutes = breakMinutes;
    }

    public void changeStatus(TournamentStatus status) {
        this.status = status;
    }

    public Long getId() {
        return id;
    }

    public Long getOrganizerId() {
        return organizerId;
    }

    public String getName() {
        return name;
    }

    public TournamentFormat getFormat() {
        return format;
    }

    public boolean isDoubleRound() {
        return doubleRound;
    }

    public OffsetDateTime getFirstKickoff() {
        return firstKickoff;
    }

    public int getMatchMinutes() {
        return matchMinutes;
    }

    public int getBreakMinutes() {
        return breakMinutes;
    }

    public TournamentStatus getStatus() {
        return status;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
