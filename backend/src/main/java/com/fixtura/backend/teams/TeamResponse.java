package com.fixtura.backend.teams;

public record TeamResponse(Long id, String name, Long managerId) {

    public static TeamResponse from(Team team) {
        return new TeamResponse(team.getId(), team.getName(), team.getManagerId());
    }
}
