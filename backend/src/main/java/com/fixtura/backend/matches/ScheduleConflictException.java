package com.fixtura.backend.matches;

import com.fixtura.backend.common.ConflictException;

public class ScheduleConflictException extends ConflictException {

    public ScheduleConflictException() {
        super("A chosen pitch is already used by another tournament at these times");
    }
}
