package com.fixtura.backend.matches;

import com.fixtura.backend.tournaments.ChosenPitch;
import com.fixtura.backend.tournaments.EnteredTeam;
import com.fixtura.backend.tournaments.InvalidTournamentException;
import com.fixtura.backend.tournaments.Tournament;
import com.fixtura.backend.tournaments.TournamentFormat;
import com.fixtura.backend.tournaments.TournamentService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

// Makes the schedule of a tournament: who plays whom, when and where.
// A league gets all its matches at once. A knockout gets the whole bracket: the matches of the first
// round with their teams, and the later matches with the teams that are already known (the byes).
// The other teams are filled in when the winners of the earlier matches are known.
@Service
public class ScheduleService {

    private final TournamentService tournamentService;
    private final MatchRepository matches;
    private final MatchViewBuilder viewBuilder;

    public ScheduleService(TournamentService tournamentService, MatchRepository matches,
                           MatchViewBuilder viewBuilder) {
        this.tournamentService = tournamentService;
        this.matches = matches;
        this.viewBuilder = viewBuilder;
    }

    // Everything happens in one transaction: either all the matches are saved and the tournament
    // starts running, or nothing changes.
    @Transactional
    public List<MatchView> generate(Long organizerId, Long tournamentId) {
        Tournament tournament = tournamentService.getDraft(organizerId, tournamentId);
        boolean league = tournament.getFormat() == TournamentFormat.LEAGUE;

        List<EnteredTeam> teams = tournamentService.listEntries(organizerId, tournamentId);
        List<ChosenPitch> pitches = tournamentService.listPitches(organizerId, tournamentId);
        if (teams.size() < 2) {
            throw new InvalidTournamentException(
                    league ? "A league needs at least 2 teams" : "A knockout needs at least 2 teams");
        }
        if (pitches.isEmpty()) {
            throw new InvalidTournamentException("Choose at least one pitch for the tournament");
        }

        List<Match> created = league
                ? leagueMatches(tournament, teams, pitches)
                : knockoutMatches(tournament, teams, pitches);
        tournamentService.start(organizerId, tournamentId);

        List<Match> sorted = new ArrayList<>(created);
        sorted.sort(Comparator.comparing(Match::getStartsAt).thenComparing(Match::getId));
        return viewBuilder.build(sorted);
    }

    @Transactional(readOnly = true)
    public List<MatchView> list(Long organizerId, Long tournamentId) {
        tournamentService.get(organizerId, tournamentId);
        return viewBuilder.build(matches.findByTournamentIdOrderByStartsAtAscIdAsc(tournamentId));
    }

    private List<Match> leagueMatches(Tournament tournament, List<EnteredTeam> teams, List<ChosenPitch> pitches) {
        List<LeagueScheduler.Round> rounds = LeagueScheduler.schedule(teams.size(), tournament.isDoubleRound());
        List<SlotPlanner.PlannedMatch> planned = SlotPlanner.plan(rounds, pitches.size(),
                tournament.getFirstKickoff(), tournament.getMatchMinutes(), tournament.getBreakMinutes());

        checkThatThePitchesAreFree(
                planned.stream().map(SlotPlanner.PlannedMatch::startsAt).min(Comparator.naturalOrder()).orElseThrow(),
                planned.stream().map(SlotPlanner.PlannedMatch::endsAt).max(Comparator.naturalOrder()).orElseThrow(),
                pitches);

        List<Match> created = planned.stream()
                .map(match -> new Match(
                        tournament.getId(),
                        pitches.get(match.pitchIndex()).pitchId(),
                        teams.get(match.home()).entryId(),
                        teams.get(match.away()).entryId(),
                        match.round(), match.startsAt(), match.endsAt()))
                .toList();
        return matches.saveAll(created);
    }

    private List<Match> knockoutMatches(Tournament tournament, List<EnteredTeam> teams, List<ChosenPitch> pitches) {
        List<KnockoutBracket.BracketMatch> bracket = KnockoutBracket.build(teams.size());

        // The matches of each round, in the order of their places in the bracket.
        Map<Integer, List<KnockoutBracket.BracketMatch>> byRound = new TreeMap<>();
        for (KnockoutBracket.BracketMatch match : bracket) {
            byRound.computeIfAbsent(match.round(), round -> new ArrayList<>()).add(match);
        }
        int rounds = byRound.size();

        List<Integer> matchesPerRound = byRound.values().stream().map(List::size).toList();
        List<SlotPlanner.Slot> slots = SlotPlanner.slots(matchesPerRound, pitches.size(),
                tournament.getFirstKickoff(), tournament.getMatchMinutes(), tournament.getBreakMinutes());
        Map<String, SlotPlanner.Slot> slotOf = new HashMap<>();
        slots.forEach(slot -> slotOf.put(slot.round() + ":" + slot.indexInRound(), slot));

        checkThatThePitchesAreFree(
                slots.stream().map(SlotPlanner.Slot::startsAt).min(Comparator.naturalOrder()).orElseThrow(),
                slots.stream().map(SlotPlanner.Slot::endsAt).max(Comparator.naturalOrder()).orElseThrow(),
                pitches);

        // The last round is saved first, because every match needs the id of the match that comes after it.
        Map<String, Match> saved = new HashMap<>();
        List<Match> created = new ArrayList<>();
        for (int round = rounds; round >= 1; round--) {
            List<KnockoutBracket.BracketMatch> inRound = byRound.get(round);
            for (int ordinal = 0; ordinal < inRound.size(); ordinal++) {
                KnockoutBracket.BracketMatch bracketMatch = inRound.get(ordinal);
                SlotPlanner.Slot slot = slotOf.get(round + ":" + ordinal);

                Match match = new Match(
                        tournament.getId(),
                        pitches.get(slot.pitchIndex()).pitchId(),
                        entryOfSeed(teams, bracketMatch.homeSeed()),
                        entryOfSeed(teams, bracketMatch.awaySeed()),
                        round, slot.startsAt(), slot.endsAt());
                if (bracketMatch.nextRound() != null) {
                    Match next = saved.get(bracketMatch.nextRound() + ":" + bracketMatch.nextPosition());
                    match.linkToNext(next.getId(), bracketMatch.winnerGoesHome() ? MatchSide.HOME : MatchSide.AWAY);
                }
                matches.save(match);
                saved.put(round + ":" + bracketMatch.position(), match);
                created.add(match);
            }
        }
        return created;
    }

    // The seed is the place of the team in the list of the teams, which is ordered by the seed. It starts at 1.
    private Long entryOfSeed(List<EnteredTeam> teams, Integer seed) {
        return seed == null ? null : teams.get(seed - 1).entryId();
    }

    // A pitch can be chosen by two tournaments of the same organizer. They must not play on it at the
    // same time. This looks at the whole period of the new schedule, so it is stricter than needed.
    // The database also refuses two overlapping matches on a pitch, as the last safety net.
    private void checkThatThePitchesAreFree(OffsetDateTime from, OffsetDateTime until, List<ChosenPitch> pitches) {
        List<Long> pitchIds = pitches.stream().map(ChosenPitch::pitchId).toList();
        if (matches.pitchesAreUsed(pitchIds, from, until)) {
            throw new ScheduleConflictException();
        }
    }
}
