package com.fixtura.backend.publicapi;

import com.fixtura.backend.matches.EventView;

import java.util.List;

// The live view of a match: the match with its score, and the events in the order of the minute.
public record PublicMatchDetails(PublicMatch match, List<EventView> events) {
}
