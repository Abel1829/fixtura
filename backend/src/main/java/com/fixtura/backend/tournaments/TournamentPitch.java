package com.fixtura.backend.tournaments;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

// A pitch that the organizer chose for a tournament. Matches can only be played on these pitches.
@Entity
@Table(name = "tournament_pitch")
public class TournamentPitch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tournament_id", nullable = false, updatable = false)
    private Long tournamentId;

    @Column(name = "pitch_id", nullable = false, updatable = false)
    private Long pitchId;

    protected TournamentPitch() {
    }

    public TournamentPitch(Long tournamentId, Long pitchId) {
        this.tournamentId = tournamentId;
        this.pitchId = pitchId;
    }

    public Long getId() {
        return id;
    }

    public Long getTournamentId() {
        return tournamentId;
    }

    public Long getPitchId() {
        return pitchId;
    }
}
