package com.fixtura.backend.publicapi;

import java.util.List;

public record PublicRound(int round, String name, List<PublicMatch> matches) {
}
