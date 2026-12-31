package com.fixtura.backend.demo;

import com.fixtura.backend.identity.AppUser;
import com.fixtura.backend.identity.CurrentUser;
import com.fixtura.backend.identity.Role;
import com.fixtura.backend.identity.UserService;
import com.fixtura.backend.matches.EventRequest;
import com.fixtura.backend.matches.MatchEventService;
import com.fixtura.backend.matches.MatchService;
import com.fixtura.backend.matches.MatchStatus;
import com.fixtura.backend.matches.MatchView;
import com.fixtura.backend.matches.ScheduleService;
import com.fixtura.backend.news.NewsService;
import com.fixtura.backend.pitches.Pitch;
import com.fixtura.backend.pitches.PitchService;
import com.fixtura.backend.teams.Player;
import com.fixtura.backend.teams.PlayerService;
import com.fixtura.backend.teams.Team;
import com.fixtura.backend.teams.TeamService;
import com.fixtura.backend.tournaments.Tournament;
import com.fixtura.backend.tournaments.TournamentRequest;
import com.fixtura.backend.tournaments.TournamentService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Fills the database with an example that is good for a demonstration: an organizer with two referees and
// a team manager, eight teams with players, a league in which a match is being played right now, a knockout with
// two semi-finals played and the final still to come, and a draft that spectators cannot see.
//
// It uses the same services as the application, so everything in the example follows the rules of the application.
@Service
public class DemoDataService {

    static final String PASSWORD = "demo-password";
    static final String ORGANIZER_EMAIL = "demo.organizer@fixtura.demo";
    static final String REFEREE_ONE_EMAIL = "demo.referee1@fixtura.demo";
    static final String REFEREE_TWO_EMAIL = "demo.referee2@fixtura.demo";
    static final String MANAGER_EMAIL = "demo.manager@fixtura.demo";

    private static final List<String> TEAM_NAMES = List.of(
            "Red Lions", "Blue Wolves", "Green Eagles", "Yellow Bees",
            "Black Panthers", "White Sharks", "Orange Foxes", "Purple Owls");

    // The minutes of the goals of each team, in the order in which they are scored.
    private static final int[] HOME_GOAL_MINUTES = {12, 34, 58, 71, 85};
    private static final int[] AWAY_GOAL_MINUTES = {19, 41, 63, 77, 88};

    private final UserService userService;
    private final PitchService pitchService;
    private final TeamService teamService;
    private final PlayerService playerService;
    private final TournamentService tournamentService;
    private final ScheduleService scheduleService;
    private final MatchService matchService;
    private final MatchEventService eventService;
    private final NewsService newsService;

    private final Map<String, Player> firstPlayerOf = new HashMap<>();

    public DemoDataService(UserService userService, PitchService pitchService, TeamService teamService,
                           PlayerService playerService, TournamentService tournamentService,
                           ScheduleService scheduleService, MatchService matchService,
                           MatchEventService eventService, NewsService newsService) {
        this.userService = userService;
        this.pitchService = pitchService;
        this.teamService = teamService;
        this.playerService = playerService;
        this.tournamentService = tournamentService;
        this.scheduleService = scheduleService;
        this.matchService = matchService;
        this.eventService = eventService;
        this.newsService = newsService;
    }

    // Returns false when the example is already there. Then nothing is changed.
    @Transactional
    public boolean load() {
        if (userService.isEmailUsed(ORGANIZER_EMAIL)) {
            return false;
        }

        Long organizerId = userService.registerOrganizer(ORGANIZER_EMAIL, PASSWORD, "Demo Organizer").getId();
        CurrentUser organizer = new CurrentUser(organizerId, Role.ORGANIZER);
        AppUser refereeOne = userService.createUserForOrganizer(
                organizerId, REFEREE_ONE_EMAIL, PASSWORD, "Demo Referee One", Role.REFEREE);
        AppUser refereeTwo = userService.createUserForOrganizer(
                organizerId, REFEREE_TWO_EMAIL, PASSWORD, "Demo Referee Two", Role.REFEREE);
        AppUser manager = userService.createUserForOrganizer(
                organizerId, MANAGER_EMAIL, PASSWORD, "Demo Team Manager", Role.TEAM_MANAGER);

        Pitch pitchOne = pitchService.create(organizerId, "Pitch 1", "Campo Rigamonti, Brescia");
        Pitch pitchTwo = pitchService.create(organizerId, "Pitch 2", "Campo Rigamonti, Brescia");

        // The team manager looks after the first team.
        Map<String, Team> teams = new HashMap<>();
        for (String name : TEAM_NAMES) {
            Long managerId = name.equals("Red Lions") ? manager.getId() : null;
            Team team = teamService.create(organizerId, name, managerId);
            teams.put(name, team);
            for (int shirt = 1; shirt <= 5; shirt++) {
                Player player = playerService.add(organizer, team.getId(), name + " Player " + shirt, shirt);
                if (shirt == 1) {
                    firstPlayerOf.put(name, player);
                }
            }
        }

        CurrentUser one = new CurrentUser(refereeOne.getId(), Role.REFEREE);
        CurrentUser two = new CurrentUser(refereeTwo.getId(), Role.REFEREE);
        CurrentUser[] referees = {one, two};

        Tournament league = loadLeague(organizerId, pitchOne, pitchTwo, teams, referees);
        Tournament cup = loadKnockout(organizerId, pitchOne, pitchTwo, teams, referees);
        loadNews(organizerId, league, cup);

        // A draft: spectators cannot see it, because it is still being set up.
        tournamentService.create(organizerId, new TournamentRequest(
                "Next Season", "LEAGUE", false, OffsetDateTime.now().plusMonths(2).truncatedTo(ChronoUnit.HOURS), null, null));
        return true;
    }

    // A league of four teams on two pitches. It started four hours ago: the first two rounds are finished,
    // and one match of the third round is in the second half, the other one has not started.
    private Tournament loadLeague(Long organizerId, Pitch pitchOne, Pitch pitchTwo,
                            Map<String, Team> teams, CurrentUser[] referees) {
        OffsetDateTime start = OffsetDateTime.now().minusHours(4).truncatedTo(ChronoUnit.HOURS);
        Tournament league = tournamentService.create(organizerId,
                new TournamentRequest("City League", "LEAGUE", false, start, null, null));
        tournamentService.choosePitch(organizerId, league.getId(), pitchOne.getId());
        tournamentService.choosePitch(organizerId, league.getId(), pitchTwo.getId());
        for (String name : TEAM_NAMES.subList(0, 4)) {
            tournamentService.enterTeam(organizerId, league.getId(), teams.get(name).getId(), null);
        }
        List<MatchView> matches = scheduleService.generate(organizerId, league.getId());

        // The matches are in the order of their time: two matches in each round.
        playMatch(organizerId, matches.get(0), referees[0], 2, 1, null, null);
        playMatch(organizerId, matches.get(1), referees[1], 0, 0, null, null);
        playMatch(organizerId, matches.get(2), referees[0], 1, 3, null, null);
        playMatch(organizerId, matches.get(3), referees[1], 2, 2, null, null);
        playUntilTheSecondHalf(organizerId, matches.get(4), referees[0], 2, 1);
        // The last match is only assigned to a referee. It starts later.
        matchService.assignReferee(organizerId, matches.get(5).id(), referees[1].id());
        return league;
    }

    // A knockout of four teams that started yesterday: both semi-finals are finished, and the final is still to come.
    private Tournament loadKnockout(Long organizerId, Pitch pitchOne, Pitch pitchTwo,
                              Map<String, Team> teams, CurrentUser[] referees) {
        OffsetDateTime start = OffsetDateTime.now().minusDays(1).truncatedTo(ChronoUnit.HOURS);
        Tournament cup = tournamentService.create(organizerId,
                new TournamentRequest("Spring Cup", "KNOCKOUT", false, start, null, null));
        tournamentService.choosePitch(organizerId, cup.getId(), pitchOne.getId());
        tournamentService.choosePitch(organizerId, cup.getId(), pitchTwo.getId());
        for (String name : TEAM_NAMES.subList(4, 8)) {
            tournamentService.enterTeam(organizerId, cup.getId(), teams.get(name).getId(), null);
        }
        List<MatchView> matches = scheduleService.generate(organizerId, cup.getId());

        // The first semi-final is won in normal time. The second is level and is decided by penalties.
        playMatch(organizerId, matches.get(0), referees[0], 2, 0, null, null);
        playMatch(organizerId, matches.get(1), referees[1], 1, 1, 3, 4);
        // The final has both teams now, and a referee.
        matchService.assignReferee(organizerId, matches.get(2).id(), referees[0].id());
        return cup;
    }

    // Three posts for the news pages: one general, and one for each tournament that spectators can see.
    private void loadNews(Long organizerId, Tournament league, Tournament cup) {
        newsService.create(organizerId, "Welcome to Fixtura",
                "This is an example of the news that an organizer writes.\n\n"
                        + "Follow the matches live, read the tables and see the brackets on the public pages.", null);
        newsService.create(organizerId, "City League: the third round is under way",
                "Two rounds are finished and one match of the third round is in the second half.\n\n"
                        + "The last match of the round starts later today.", league.getId());
        newsService.create(organizerId, "Spring Cup: the final is set",
                "Both semi-finals are played. One of them was decided on penalties.\n\n"
                        + "The final is next.", cup.getId());
    }

    // A whole match: the referee is assigned, the goals are scored in the right half, and the match ends.
    private void playMatch(Long organizerId, MatchView match, CurrentUser referee, int homeGoals, int awayGoals,
                           Integer homePenalties, Integer awayPenalties) {
        matchService.assignReferee(organizerId, match.id(), referee.id());
        matchService.advance(referee, match.id(), MatchStatus.FIRST_HALF);
        goals(referee, match, homeGoals, awayGoals, true);
        matchService.advance(referee, match.id(), MatchStatus.HALF_TIME);
        matchService.advance(referee, match.id(), MatchStatus.SECOND_HALF);
        goals(referee, match, homeGoals, awayGoals, false);
        if (homePenalties != null) {
            matchService.recordPenalties(referee, match.id(), homePenalties, awayPenalties);
        }
        matchService.advance(referee, match.id(), MatchStatus.FINISHED);
    }

    // A match that is being played now: it is in the second half and it has not ended.
    private void playUntilTheSecondHalf(Long organizerId, MatchView match, CurrentUser referee,
                                        int homeGoals, int awayGoals) {
        matchService.assignReferee(organizerId, match.id(), referee.id());
        matchService.advance(referee, match.id(), MatchStatus.FIRST_HALF);
        goals(referee, match, homeGoals, awayGoals, true);
        matchService.advance(referee, match.id(), MatchStatus.HALF_TIME);
        matchService.advance(referee, match.id(), MatchStatus.SECOND_HALF);
        goals(referee, match, homeGoals, awayGoals, false);
    }

    // The goals of the first half are the ones before the 46th minute, and the others are in the second half.
    private void goals(CurrentUser referee, MatchView match, int homeGoals, int awayGoals, boolean firstHalf) {
        goalsOfTeam(referee, match, match.homeTeam(), HOME_GOAL_MINUTES, homeGoals, firstHalf);
        goalsOfTeam(referee, match, match.awayTeam(), AWAY_GOAL_MINUTES, awayGoals, firstHalf);
    }

    private void goalsOfTeam(CurrentUser referee, MatchView match, String team, int[] minutes, int count,
                             boolean firstHalf) {
        for (int goal = 0; goal < count; goal++) {
            boolean inFirstHalf = minutes[goal] <= 45;
            if (inFirstHalf == firstHalf) {
                eventService.record(referee, match.id(),
                        new EventRequest("GOAL", firstPlayerOf.get(team).getId(), null, minutes[goal], null));
            }
        }
    }
}
