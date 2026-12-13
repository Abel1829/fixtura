package com.fixtura.backend.matches;

import com.fixtura.backend.common.ConflictException;

public class RefereeBusyException extends ConflictException {

    public RefereeBusyException() {
        super("The referee already has a match at this time");
    }
}
