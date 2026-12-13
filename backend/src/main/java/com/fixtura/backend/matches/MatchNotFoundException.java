package com.fixtura.backend.matches;

import com.fixtura.backend.common.NotFoundException;

public class MatchNotFoundException extends NotFoundException {

    public MatchNotFoundException() {
        super("The match does not exist");
    }
}
