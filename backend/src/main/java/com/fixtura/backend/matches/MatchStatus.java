package com.fixtura.backend.matches;

// A match goes through these five statuses, always in this order.
public enum MatchStatus {
    SCHEDULED,
    FIRST_HALF,
    HALF_TIME,
    SECOND_HALF,
    FINISHED;

    // The status that follows this one. A finished match has no next status.
    public MatchStatus next() {
        return switch (this) {
            case SCHEDULED -> FIRST_HALF;
            case FIRST_HALF -> HALF_TIME;
            case HALF_TIME -> SECOND_HALF;
            case SECOND_HALF -> FINISHED;
            case FINISHED -> throw new IllegalStateException("A finished match has no next status");
        };
    }

    // Events can only be recorded while the ball is in play.
    public boolean isInPlay() {
        return this == FIRST_HALF || this == SECOND_HALF;
    }
}
