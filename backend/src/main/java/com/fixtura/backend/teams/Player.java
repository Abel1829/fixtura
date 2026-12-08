package com.fixtura.backend.teams;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;

@Entity
@Table(name = "player")
public class Player {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "team_id", nullable = false, updatable = false)
    private Long teamId;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Column(name = "shirt_number", nullable = false)
    private int shirtNumber;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected Player() {
    }

    public Player(Long teamId, String fullName, int shirtNumber) {
        this.teamId = teamId;
        this.fullName = fullName;
        this.shirtNumber = shirtNumber;
        this.createdAt = OffsetDateTime.now();
    }

    public void change(String fullName, int shirtNumber) {
        this.fullName = fullName;
        this.shirtNumber = shirtNumber;
    }

    public Long getId() {
        return id;
    }

    public Long getTeamId() {
        return teamId;
    }

    public String getFullName() {
        return fullName;
    }

    public int getShirtNumber() {
        return shirtNumber;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
