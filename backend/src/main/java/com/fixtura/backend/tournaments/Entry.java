package com.fixtura.backend.tournaments;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

// A team that takes part in a tournament. The seed decides who gets a bye in a knockout.
@Entity
@Table(name = "entry")
public class Entry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tournament_id", nullable = false, updatable = false)
    private Long tournamentId;

    @Column(name = "team_id", nullable = false, updatable = false)
    private Long teamId;

    @Column(nullable = false)
    private int seed;

    protected Entry() {
    }

    public Entry(Long tournamentId, Long teamId, int seed) {
        this.tournamentId = tournamentId;
        this.teamId = teamId;
        this.seed = seed;
    }

    public Long getId() {
        return id;
    }

    public Long getTournamentId() {
        return tournamentId;
    }

    public Long getTeamId() {
        return teamId;
    }

    public int getSeed() {
        return seed;
    }
}
