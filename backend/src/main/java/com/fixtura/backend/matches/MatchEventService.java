package com.fixtura.backend.matches;

import com.fixtura.backend.identity.CurrentUser;
import com.fixtura.backend.teams.Player;
import com.fixtura.backend.teams.PlayerService;
import com.fixtura.backend.tournaments.EnteredTeam;
import com.fixtura.backend.tournaments.TournamentService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

// The events of a match: goals, cards and substitutions, recorded by the referee while the match is played.
@Service
public class MatchEventService {

    static final int MAX_MINUTE = 130;
    static final int MAX_ADDED_MINUTE = 30;

    private final MatchService matchService;
    private final MatchEventRepository events;
    private final TournamentService tournamentService;
    private final PlayerService playerService;
    private final MatchViewBuilder viewBuilder;

    public MatchEventService(MatchService matchService, MatchEventRepository events,
                             TournamentService tournamentService, PlayerService playerService,
                             MatchViewBuilder viewBuilder) {
        this.matchService = matchService;
        this.events = events;
        this.tournamentService = tournamentService;
        this.playerService = playerService;
        this.viewBuilder = viewBuilder;
    }

    // The two teams of a match, as team ids.
    private record Sides(Long homeTeamId, Long awayTeamId) {

        boolean contains(Long teamId) {
            return homeTeamId.equals(teamId) || awayTeamId.equals(teamId);
        }
    }

    @Transactional
    public void record(CurrentUser referee, Long matchId, EventRequest request) {
        Match match = matchService.getForReferee(referee, matchId);
        if (!match.getStatus().isInPlay()) {
            throw new MatchNotInPlayException();
        }

        EventType type = parseType(request.type());
        int minute = checkMinute(request.minute(), MAX_MINUTE, "The minute");
        int addedMinute = checkMinute(request.addedMinute() == null ? Integer.valueOf(0) : request.addedMinute(),
                MAX_ADDED_MINUTE, "The added minutes");

        Sides sides = sidesOf(match);
        Player player = playerOfTheMatch(request.playerId(), sides, "The player");
        checkHasNotLeft(matchId, player, "This player has already left the match");

        Long otherPlayerId = null;
        if (type == EventType.SUBSTITUTION) {
            Player incoming = playerOfTheMatch(request.otherPlayerId(), sides, "The player who comes on");
            if (incoming.getId().equals(player.getId()) || !incoming.getTeamId().equals(player.getTeamId())) {
                throw new InvalidEventException("A substitution needs two different players of the same team");
            }
            checkHasNotLeft(matchId, incoming, "The player who comes on has already left the match");
            otherPlayerId = incoming.getId();
        }

        // A second yellow card in the same match also sends the player off.
        boolean secondYellow = type == EventType.YELLOW_CARD
                && events.existsByMatchIdAndPlayerIdAndEventType(matchId, player.getId(), EventType.YELLOW_CARD);

        events.save(new MatchEvent(matchId, player.getTeamId(), player.getId(), otherPlayerId, type,
                minute, addedMinute));
        if (secondYellow) {
            events.save(new MatchEvent(matchId, player.getTeamId(), player.getId(), null, EventType.RED_CARD,
                    minute, addedMinute));
        }
    }

    // The referee can take away an event that was entered by mistake, while the match is in play.
    @Transactional
    public void remove(CurrentUser referee, Long matchId, Long eventId) {
        Match match = matchService.getForReferee(referee, matchId);
        if (!match.getStatus().isInPlay()) {
            throw new MatchNotInPlayException();
        }
        MatchEvent event = events.findByIdAndMatchId(eventId, matchId).orElseThrow(EventNotFoundException::new);
        events.delete(event);
    }

    // The organizer of the tournament and the referee of the match can see the match, with its score.
    @Transactional(readOnly = true)
    public MatchDetails details(CurrentUser user, Long matchId) {
        Match match = matchService.getForUser(user, matchId);
        MatchView view = viewBuilder.build(List.of(match)).get(0);
        if (match.getHomeEntryId() == null || match.getAwayEntryId() == null) {
            return new MatchDetails(view, 0, 0, List.of());
        }
        List<MatchEvent> list = events.findByMatchIdOrderByMinuteAscAddedMinuteAscIdAsc(matchId);
        ScoreCalculator.Score score = matchService.scoreOf(match);

        List<EventView> views = list.stream().map(this::view).toList();
        return new MatchDetails(view, score.home(), score.away(), views);
    }

    // The events of a match, in the order of the minute. There is no check of who asks.
    // The caller has already checked that the match may be seen.
    @Transactional(readOnly = true)
    public List<EventView> eventsOf(Long matchId) {
        return events.findByMatchIdOrderByMinuteAscAddedMinuteAscIdAsc(matchId).stream().map(this::view).toList();
    }

    private EventView view(MatchEvent event) {
        return new EventView(event.getId(), event.getEventType().name(), event.getMinute(), event.getAddedMinute(),
                event.getTeamId(), event.getPlayerId(), nameOf(event.getPlayerId()),
                event.getOtherPlayerId(), event.getOtherPlayerId() == null ? null : nameOf(event.getOtherPlayerId()));
    }

    private String nameOf(Long playerId) {
        return playerService.findById(playerId).map(Player::getFullName).orElse("?");
    }

    private Sides sidesOf(Match match) {
        List<EnteredTeam> teams = tournamentService.entriesOfTournament(match.getTournamentId());
        Long home = teamOfEntry(teams, match.getHomeEntryId());
        Long away = teamOfEntry(teams, match.getAwayEntryId());
        return new Sides(home, away);
    }

    private Long teamOfEntry(List<EnteredTeam> teams, Long entryId) {
        return teams.stream()
                .filter(team -> team.entryId().equals(entryId))
                .map(EnteredTeam::teamId)
                .findFirst()
                .orElseThrow(() -> new InvalidMatchException("The match has no team yet"));
    }

    private Player playerOfTheMatch(Long playerId, Sides sides, String label) {
        if (playerId == null) {
            throw new InvalidEventException(label + " is missing");
        }
        Player player = playerService.findById(playerId)
                .orElseThrow(() -> new InvalidEventException(label + " does not exist"));
        if (!sides.contains(player.getTeamId())) {
            throw new InvalidEventException(label + " does not play in this match");
        }
        return player;
    }

    // A player who was sent off or who was substituted does not take part any more.
    private void checkHasNotLeft(Long matchId, Player player, String message) {
        boolean sentOff = events.existsByMatchIdAndPlayerIdAndEventType(matchId, player.getId(), EventType.RED_CARD);
        boolean substituted = events.existsByMatchIdAndPlayerIdAndEventType(matchId, player.getId(), EventType.SUBSTITUTION);
        if (sentOff || substituted) {
            throw new InvalidEventException(message);
        }
    }

    private EventType parseType(String type) {
        if (type == null) {
            throw new InvalidEventException("The type of the event is not valid");
        }
        try {
            return EventType.valueOf(type.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new InvalidEventException("The type of the event is not valid");
        }
    }

    private int checkMinute(Integer value, int max, String label) {
        if (value == null || value < 0 || value > max) {
            throw new InvalidEventException(label + " must be between 0 and " + max);
        }
        return value;
    }
}
