package com.fixtura.backend.tournaments;

import com.fixtura.backend.common.NotFoundException;

public class EntryNotFoundException extends NotFoundException {

    public EntryNotFoundException() {
        super("This team is not in the tournament");
    }
}
