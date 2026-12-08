package com.fixtura.backend.teams;

import com.fixtura.backend.common.NotFoundException;

public class TeamNotFoundException extends NotFoundException {

    public TeamNotFoundException() {
        super("The team does not exist");
    }
}
