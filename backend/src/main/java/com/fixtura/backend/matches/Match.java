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
@Table(name = "match")
public class Match {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tournament_id", nullable = false, updatable = false)
    private Long tournamentId;

    @Column(name = "pitch_id", nullable = false)
    private Long pitchId;

    // The two teams are given as entries of the tournament. "Home" only means the team that is listed first.
    @Column(name = "home_entry_id")
    private Long homeEntryId;

    @Column(name = "away_entry_id")
    private Long awayEntryId;

    @Column(name = "referee_id")
    private Long refereeId;

    @Column(name = "round_number", nullable = false)
    private int roundNumber;

    @Column(name = "starts_at", nullable = false)
    private OffsetDateTime startsAt;

    @Column(name = "ends_at", nullable = false)
    private OffsetDateTime endsAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MatchStatus status;

    // In a knockout, the winner of this match goes to the next match, to the given side.
    @Column(name = "next_match_id")
    private Long nextMatchId;

    @Enumerated(EnumType.STRING)
    @Column(name = "next_match_slot")
    private MatchSide nextMatchSlot;

    // The result of a penalty shoot-out. Only a knockout match that is level has one.
    @Column(name = "home_penalties")
    private Integer homePenalties;

    @Column(name = "away_penalties")
    private Integer awayPenalties;

    @Column(name = "finished_at")
    private OffsetDateTime finishedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected Match() {
    }

    public Match(Long tournamentId, Long pitchId, Long homeEntryId, Long awayEntryId, int roundNumber,
                 OffsetDateTime startsAt, OffsetDateTime endsAt) {
        this.tournamentId = tournamentId;
        this.pitchId = pitchId;
        this.homeEntryId = homeEntryId;
        this.awayEntryId = awayEntryId;
        this.roundNumber = roundNumber;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.status = MatchStatus.SCHEDULED;
        this.createdAt = OffsetDateTime.now();
    }

    public void linkToNext(Long nextMatchId, MatchSide side) {
        this.nextMatchId = nextMatchId;
        this.nextMatchSlot = side;
    }

    public void recordPenalties(Integer homePenalties, Integer awayPenalties) {
        this.homePenalties = homePenalties;
        this.awayPenalties = awayPenalties;
    }

    public boolean hasPenalties() {
        return homePenalties != null && awayPenalties != null;
    }

    // The winner of an earlier match takes its place in this match.
    public void placeTeam(MatchSide side, Long entryId) {
        Long current = side == MatchSide.HOME ? homeEntryId : awayEntryId;
        if (current != null && !current.equals(entryId)) {
            throw new IllegalStateException("This place in the match is already taken");
        }
        if (side == MatchSide.HOME) {
            this.homeEntryId = entryId;
        } else {
            this.awayEntryId = entryId;
        }
    }

    public void assignReferee(Long refereeId) {
        this.refereeId = refereeId;
    }

    // Moves the match to the next status. The service has already checked that this is the right one.
    public void advanceTo(MatchStatus newStatus) {
        this.status = newStatus;
        if (newStatus == MatchStatus.FINISHED) {
            this.finishedAt = OffsetDateTime.now();
        }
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

    public Long getHomeEntryId() {
        return homeEntryId;
    }

    public Long getAwayEntryId() {
        return awayEntryId;
    }

    public Long getRefereeId() {
        return refereeId;
    }

    public int getRoundNumber() {
        return roundNumber;
    }

    public OffsetDateTime getStartsAt() {
        return startsAt;
    }

    public OffsetDateTime getEndsAt() {
        return endsAt;
    }

    public MatchStatus getStatus() {
        return status;
    }

    public Long getNextMatchId() {
        return nextMatchId;
    }

    public MatchSide getNextMatchSlot() {
        return nextMatchSlot;
    }

    public Integer getHomePenalties() {
        return homePenalties;
    }

    public Integer getAwayPenalties() {
        return awayPenalties;
    }

    public OffsetDateTime getFinishedAt() {
        return finishedAt;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
