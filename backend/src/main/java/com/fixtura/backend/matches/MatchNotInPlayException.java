package com.fixtura.backend.matches;

import com.fixtura.backend.common.ConflictException;

public class MatchNotInPlayException extends ConflictException {

    public MatchNotInPlayException() {
        super("Events can only be recorded while the match is in the first or the second half");
    }
}
