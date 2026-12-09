package com.fixtura.backend.teams;

import com.fixtura.backend.identity.CurrentUser;
import com.fixtura.backend.identity.Role;
import com.fixtura.backend.identity.UserService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class TeamService {

    static final int MAX_NAME_LENGTH = 100;

    private final TeamRepository teams;
    private final UserService userService;

    public TeamService(TeamRepository teams, UserService userService) {
        this.teams = teams;
        this.userService = userService;
    }

    @Transactional
    public Team create(Long ownerId, String name, Long managerId) {
        String cleanName = cleanName(name);
        if (teams.existsByOwnerIdAndNameIgnoreCase(ownerId, cleanName)) {
            throw new TeamNameAlreadyUsedException(cleanName);
        }
        checkManager(ownerId, managerId, null);
        return teams.save(new Team(ownerId, cleanName, managerId));
    }

    @Transactional(readOnly = true)
    public List<Team> list(Long ownerId) {
        return teams.findByOwnerIdOrderByName(ownerId);
    }

    @Transactional(readOnly = true)
    public Team getForOrganizer(Long ownerId, Long teamId) {
        return teams.findByIdAndOwnerId(teamId, ownerId).orElseThrow(TeamNotFoundException::new);
    }

    // The team that a team manager manages.
    @Transactional(readOnly = true)
    public Team getOfManager(Long managerId) {
        return teams.findByManagerId(managerId).orElseThrow(TeamNotFoundException::new);
    }

    // Who may reach a team: its organizer, and its team manager. Everybody else does not find it.
    @Transactional(readOnly = true)
    public Team getForUser(CurrentUser user, Long teamId) {
        Optional<Team> team = Optional.empty();
        if (user.role() == Role.ORGANIZER) {
            team = teams.findByIdAndOwnerId(teamId, user.id());
        } else if (user.role() == Role.TEAM_MANAGER) {
            team = teams.findByIdAndManagerId(teamId, user.id());
        }
        return team.orElseThrow(TeamNotFoundException::new);
    }

    @Transactional
    public Team update(Long ownerId, Long teamId, String name, Long managerId) {
        Team team = getForOrganizer(ownerId, teamId);
        String cleanName = cleanName(name);
        if (teams.existsByOwnerIdAndNameIgnoreCaseAndIdNot(ownerId, cleanName, teamId)) {
            throw new TeamNameAlreadyUsedException(cleanName);
        }
        checkManager(ownerId, managerId, teamId);
        team.change(cleanName, managerId);
        return team;
    }

    // The database refuses to delete a team that takes part in a tournament.
    @Transactional
    public void delete(Long ownerId, Long teamId) {
        Team team = getForOrganizer(ownerId, teamId);
        try {
            teams.delete(team);
            teams.flush();
        } catch (DataIntegrityViolationException exception) {
            throw new TeamInUseException();
        }
    }

    // A manager must be a team manager of the same organizer, and must not manage another team.
    private void checkManager(Long ownerId, Long managerId, Long teamId) {
        if (managerId == null) {
            return;
        }
        boolean valid = userService.findById(managerId)
                .filter(user -> user.getRole() == Role.TEAM_MANAGER)
                .filter(user -> ownerId.equals(user.getOrganizerId()))
                .isPresent();
        if (!valid) {
            throw new InvalidTeamException("The team manager does not exist or does not belong to you");
        }
        boolean alreadyAssigned = teamId == null
                ? teams.existsByManagerId(managerId)
                : teams.existsByManagerIdAndIdNot(managerId, teamId);
        if (alreadyAssigned) {
            throw new TeamManagerAlreadyAssignedException();
        }
    }

    private String cleanName(String name) {
        if (name == null || name.isBlank()) {
            throw new InvalidTeamException("The name must not be empty");
        }
        String clean = name.trim();
        if (clean.length() > MAX_NAME_LENGTH) {
            throw new InvalidTeamException("The name must have at most " + MAX_NAME_LENGTH + " characters");
        }
        return clean;
    }
}
