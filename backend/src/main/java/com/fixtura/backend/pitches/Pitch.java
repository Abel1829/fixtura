package com.fixtura.backend.pitches;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;

@Entity
@Table(name = "pitch")
public class Pitch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // The organizer who owns the pitch. Only the id is stored, so this module does not depend on identity.
    @Column(name = "owner_id", nullable = false, updatable = false)
    private Long ownerId;

    @Column(nullable = false)
    private String name;

    @Column(name = "location_name", nullable = false)
    private String locationName;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected Pitch() {
    }

    public Pitch(Long ownerId, String name, String locationName) {
        this.ownerId = ownerId;
        this.name = name;
        this.locationName = locationName;
        this.createdAt = OffsetDateTime.now();
    }

    public void change(String name, String locationName) {
        this.name = name;
        this.locationName = locationName;
    }

    public Long getId() {
        return id;
    }

    public Long getOwnerId() {
        return ownerId;
    }

    public String getName() {
        return name;
    }

    public String getLocationName() {
        return locationName;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
