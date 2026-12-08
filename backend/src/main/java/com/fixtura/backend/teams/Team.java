package com.fixtura.backend.teams;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;

@Entity
@Table(name = "team")
public class Team {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "owner_id", nullable = false, updatable = false)
    private Long ownerId;

    // The team manager, a user with the role TEAM_MANAGER. A team can be without one.
    @Column(name = "manager_id")
    private Long managerId;

    @Column(nullable = false)
    private String name;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected Team() {
    }

    public Team(Long ownerId, String name, Long managerId) {
        this.ownerId = ownerId;
        this.name = name;
        this.managerId = managerId;
        this.createdAt = OffsetDateTime.now();
    }

    public void change(String name, Long managerId) {
        this.name = name;
        this.managerId = managerId;
    }

    public Long getId() {
        return id;
    }

    public Long getOwnerId() {
        return ownerId;
    }

    public Long getManagerId() {
        return managerId;
    }

    public String getName() {
        return name;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
