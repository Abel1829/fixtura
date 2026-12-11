package com.fixtura.backend.matches;

import com.fixtura.backend.tournaments.ChosenPitch;
import com.fixtura.backend.tournaments.EnteredTeam;
import com.fixtura.backend.tournaments.InvalidTournamentException;
import com.fixtura.backend.tournaments.Tournament;
import com.fixtura.backend.tournaments.TournamentFormat;
import com.fixtura.backend.tournaments.TournamentService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Makes the schedule of a tournament: who plays whom, when and where.
@Service
public class ScheduleService {

    private final TournamentService tournamentService;
    private final MatchRepository matches;

    public ScheduleService(TournamentService tournamentService, MatchRepository matches) {
        this.tournamentService = tournamentService;
        this.matches = matches;
    }

    // Everything happens in one transaction: either all the matches are saved and the tournament
    // starts running, or nothing changes.
    @Transactional
    public List<MatchView> generate(Long organizerId, Long tournamentId) {
        Tournament tournament = tournamentService.getDraft(organizerId, tournamentId);
        if (tournament.getFormat() != TournamentFormat.LEAGUE) {
            throw new InvalidTournamentException("This format cannot be scheduled yet");
        }

        List<EnteredTeam> teams = tournamentService.listEntries(organizerId, tournamentId);
        List<ChosenPitch> pitches = tournamentService.listPitches(organizerId, tournamentId);
        if (teams.size() < 2) {
            throw new InvalidTournamentException("A league needs at least 2 teams");
        }
        if (pitches.isEmpty()) {
            throw new InvalidTournamentException("Choose at least one pitch for the tournament");
        }

        List<LeagueScheduler.Round> rounds = LeagueScheduler.schedule(teams.size(), tournament.isDoubleRound());
        List<SlotPlanner.PlannedMatch> planned = SlotPlanner.plan(rounds, pitches.size(),
                tournament.getFirstKickoff(), tournament.getMatchMinutes(), tournament.getBreakMinutes());

        checkThatThePitchesAreFree(planned, pitches);

        List<Match> created = planned.stream()
                .map(match -> new Match(
                        tournamentId,
                        pitches.get(match.pitchIndex()).pitchId(),
                        teams.get(match.home()).entryId(),
                        teams.get(match.away()).entryId(),
                        match.round(), match.startsAt(), match.endsAt()))
                .toList();
        matches.saveAll(created);

        tournamentService.start(organizerId, tournamentId);
        return views(created, teams, pitches);
    }

    @Transactional(readOnly = true)
    public List<MatchView> list(Long organizerId, Long tournamentId) {
        tournamentService.get(organizerId, tournamentId);
        List<EnteredTeam> teams = tournamentService.listEntries(organizerId, tournamentId);
        List<ChosenPitch> pitches = tournamentService.listPitches(organizerId, tournamentId);
        return views(matches.findByTournamentIdOrderByStartsAtAscIdAsc(tournamentId), teams, pitches);
    }

    // A pitch can be chosen by two tournaments of the same organizer. They must not play on it at the
    // same time. This looks at the whole period of the new schedule, so it is stricter than needed.
    // The database also refuses two overlapping matches on a pitch, as the last safety net.
    private void checkThatThePitchesAreFree(List<SlotPlanner.PlannedMatch> planned, List<ChosenPitch> pitches) {
        var from = planned.stream().map(SlotPlanner.PlannedMatch::startsAt).min(java.util.Comparator.naturalOrder()).orElseThrow();
        var until = planned.stream().map(SlotPlanner.PlannedMatch::endsAt).max(java.util.Comparator.naturalOrder()).orElseThrow();
        List<Long> pitchIds = pitches.stream().map(ChosenPitch::pitchId).toList();

        if (matches.pitchesAreUsed(pitchIds, from, until)) {
            throw new ScheduleConflictException();
        }
    }

    private List<MatchView> views(List<Match> list, List<EnteredTeam> teams, List<ChosenPitch> pitches) {
        Map<Long, String> teamNames = new HashMap<>();
        teams.forEach(team -> teamNames.put(team.entryId(), team.teamName()));
        Map<Long, String> pitchNames = new HashMap<>();
        pitches.forEach(pitch -> pitchNames.put(pitch.pitchId(), pitch.name()));

        return list.stream()
                .map(match -> new MatchView(
                        match.getId(), match.getRoundNumber(), match.getStartsAt(), match.getEndsAt(),
                        match.getPitchId(), pitchNames.get(match.getPitchId()),
                        match.getHomeEntryId(), teamNames.get(match.getHomeEntryId()),
                        match.getAwayEntryId(), teamNames.get(match.getAwayEntryId()),
                        match.getStatus().name()))
                .toList();
    }
}
