package com.fixtura.backend.teams;

import com.fixtura.backend.common.ConflictException;

public class TeamManagerAlreadyAssignedException extends ConflictException {

    public TeamManagerAlreadyAssignedException() {
        super("This team manager already manages another team");
    }
}
