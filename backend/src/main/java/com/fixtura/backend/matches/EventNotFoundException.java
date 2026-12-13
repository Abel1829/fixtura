package com.fixtura.backend.matches;

import com.fixtura.backend.common.NotFoundException;

public class EventNotFoundException extends NotFoundException {

    public EventNotFoundException() {
        super("The event does not exist");
    }
}
