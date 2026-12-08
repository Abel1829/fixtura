package com.fixtura.backend.teams;

import com.fixtura.backend.common.NotFoundException;

public class PlayerNotFoundException extends NotFoundException {

    public PlayerNotFoundException() {
        super("The player does not exist");
    }
}
