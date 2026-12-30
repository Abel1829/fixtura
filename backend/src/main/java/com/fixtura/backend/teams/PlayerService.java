package com.fixtura.backend.teams;

import com.fixtura.backend.identity.CurrentUser;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

// Every method first asks the team service whether this user may reach the team.
// A team that the user may not reach is "not found", and so are all its players.
@Service
public class PlayerService {

    static final int MAX_NAME_LENGTH = 100;
    static final int MIN_SHIRT_NUMBER = 1;
    static final int MAX_SHIRT_NUMBER = 99;

    private final PlayerRepository players;
    private final TeamService teamService;

    public PlayerService(PlayerRepository players, TeamService teamService) {
        this.players = players;
        this.teamService = teamService;
    }

    @Transactional
    public Player add(CurrentUser user, Long teamId, String fullName, Integer shirtNumber) {
        Team team = teamService.getForUser(user, teamId);
        String cleanName = cleanName(fullName);
        int number = checkShirtNumber(shirtNumber);

        if (players.existsByTeamIdAndShirtNumber(team.getId(), number)) {
            throw new ShirtNumberAlreadyUsedException(number);
        }
        return players.save(new Player(team.getId(), cleanName, number));
    }

    @Transactional(readOnly = true)
    public List<Player> list(CurrentUser user, Long teamId) {
        Team team = teamService.getForUser(user, teamId);
        return players.findByTeamIdOrderByShirtNumber(team.getId());
    }

    @Transactional
    public Player update(CurrentUser user, Long teamId, Long playerId, String fullName, Integer shirtNumber) {
        Team team = teamService.getForUser(user, teamId);
        Player player = players.findByIdAndTeamId(playerId, team.getId())
                .orElseThrow(PlayerNotFoundException::new);
        String cleanName = cleanName(fullName);
        int number = checkShirtNumber(shirtNumber);

        if (players.existsByTeamIdAndShirtNumberAndIdNot(team.getId(), number, playerId)) {
            throw new ShirtNumberAlreadyUsedException(number);
        }
        player.change(cleanName, number);
        return player;
    }

    // The database refuses to delete a player who has events in a match.
    @Transactional
    public void delete(CurrentUser user, Long teamId, Long playerId) {
        Team team = teamService.getForUser(user, teamId);
        Player player = players.findByIdAndTeamId(playerId, team.getId())
                .orElseThrow(PlayerNotFoundException::new);
        try {
            players.delete(player);
            players.flush();
        } catch (DataIntegrityViolationException exception) {
            throw new PlayerInUseException();
        }
    }

    // For the matches module. There is no check of who asks. The caller must already have
    // checked that the user may see the match that the player plays in.
    @Transactional(readOnly = true)
    public Optional<Player> findById(Long playerId) {
        return players.findById(playerId);
    }

    // For the matches module, to show the two squads of a match to its referee. There is no check of who asks.
    // The caller must already have checked that the user is the referee of the match.
    @Transactional(readOnly = true)
    public List<Player> playersOfTeam(Long teamId) {
        return players.findByTeamIdOrderByShirtNumber(teamId);
    }

    private String cleanName(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            throw new InvalidPlayerException("The name must not be empty");
        }
        String clean = fullName.trim();
        if (clean.length() > MAX_NAME_LENGTH) {
            throw new InvalidPlayerException("The name must have at most " + MAX_NAME_LENGTH + " characters");
        }
        return clean;
    }

    private int checkShirtNumber(Integer shirtNumber) {
        if (shirtNumber == null || shirtNumber < MIN_SHIRT_NUMBER || shirtNumber > MAX_SHIRT_NUMBER) {
            throw new InvalidPlayerException(
                    "The shirt number must be between " + MIN_SHIRT_NUMBER + " and " + MAX_SHIRT_NUMBER);
        }
        return shirtNumber;
    }
}
