package com.fixtura.backend.tournaments;

import com.fixtura.backend.pitches.Pitch;
import com.fixtura.backend.pitches.PitchService;
import com.fixtura.backend.teams.Team;
import com.fixtura.backend.teams.TeamService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

// A tournament starts as a draft. While it is a draft, the organizer sets it up: the details,
// the pitches and the teams. When the schedule is made, it is running and nothing of this changes.
@Service
public class TournamentService {

    static final int MAX_NAME_LENGTH = 100;
    static final int DEFAULT_MATCH_MINUTES = 90;
    static final int DEFAULT_BREAK_MINUTES = 15;
    static final int MIN_MATCH_MINUTES = 10;
    static final int MAX_MATCH_MINUTES = 180;
    static final int MIN_BREAK_MINUTES = 0;
    static final int MAX_BREAK_MINUTES = 120;

    private final TournamentRepository tournaments;
    private final TournamentPitchRepository tournamentPitches;
    private final EntryRepository entries;
    private final PitchService pitchService;
    private final TeamService teamService;

    public TournamentService(TournamentRepository tournaments, TournamentPitchRepository tournamentPitches,
                             EntryRepository entries, PitchService pitchService, TeamService teamService) {
        this.tournaments = tournaments;
        this.tournamentPitches = tournamentPitches;
        this.entries = entries;
        this.pitchService = pitchService;
        this.teamService = teamService;
    }

    // ---------- the tournament ----------

    @Transactional
    public Tournament create(Long organizerId, TournamentRequest request) {
        String name = cleanName(request.name());
        if (tournaments.existsByOrganizerIdAndNameIgnoreCase(organizerId, name)) {
            throw new TournamentNameAlreadyUsedException(name);
        }
        Details details = details(request);
        return tournaments.save(new Tournament(organizerId, name, details.format(), details.doubleRound(),
                details.firstKickoff(), details.matchMinutes(), details.breakMinutes()));
    }

    @Transactional(readOnly = true)
    public List<Tournament> list(Long organizerId) {
        return tournaments.findByOrganizerIdOrderByName(organizerId);
    }

    @Transactional(readOnly = true)
    public Tournament get(Long organizerId, Long tournamentId) {
        return tournaments.findByIdAndOrganizerId(tournamentId, organizerId)
                .orElseThrow(TournamentNotFoundException::new);
    }

    @Transactional
    public Tournament update(Long organizerId, Long tournamentId, TournamentRequest request) {
        Tournament tournament = draft(organizerId, tournamentId);
        String name = cleanName(request.name());
        if (tournaments.existsByOrganizerIdAndNameIgnoreCaseAndIdNot(organizerId, name, tournamentId)) {
            throw new TournamentNameAlreadyUsedException(name);
        }
        Details details = details(request);
        tournament.change(name, details.format(), details.doubleRound(),
                details.firstKickoff(), details.matchMinutes(), details.breakMinutes());
        return tournament;
    }

    // The pitches and the entries of the tournament are deleted with it (on delete cascade).
    @Transactional
    public void delete(Long organizerId, Long tournamentId) {
        tournaments.delete(draft(organizerId, tournamentId));
    }

    // ---------- the pitches of a tournament ----------

    @Transactional
    public void choosePitch(Long organizerId, Long tournamentId, Long pitchId) {
        Tournament tournament = draft(organizerId, tournamentId);
        // The pitch must belong to the same organizer, otherwise it is not found.
        Pitch pitch = pitchService.get(organizerId, pitchId);

        if (tournamentPitches.existsByTournamentIdAndPitchId(tournament.getId(), pitch.getId())) {
            throw new PitchAlreadyChosenException();
        }
        tournamentPitches.save(new TournamentPitch(tournament.getId(), pitch.getId()));
    }

    @Transactional
    public void removePitch(Long organizerId, Long tournamentId, Long pitchId) {
        Tournament tournament = draft(organizerId, tournamentId);
        TournamentPitch chosen = tournamentPitches.findByTournamentIdAndPitchId(tournament.getId(), pitchId)
                .orElseThrow(ChosenPitchNotFoundException::new);
        tournamentPitches.delete(chosen);
    }

    @Transactional(readOnly = true)
    public List<ChosenPitch> listPitches(Long organizerId, Long tournamentId) {
        get(organizerId, tournamentId);
        return pitchesOfTournament(tournamentId);
    }

    // ---------- the teams of a tournament ----------

    @Transactional
    public Entry enterTeam(Long organizerId, Long tournamentId, Long teamId, Integer seed) {
        Tournament tournament = draft(organizerId, tournamentId);
        // The team must belong to the same organizer, otherwise it is not found.
        Team team = teamService.getForOrganizer(organizerId, teamId);

        if (entries.existsByTournamentIdAndTeamId(tournament.getId(), team.getId())) {
            throw new TeamAlreadyEnteredException();
        }
        if (entries.teamIsInAnotherUnfinishedTournament(team.getId(), tournament.getId(), TournamentStatus.FINISHED)) {
            throw new TeamInAnotherTournamentException();
        }

        int chosenSeed = seed == null ? entries.highestSeed(tournament.getId()) + 1 : checkSeed(seed);
        if (entries.existsByTournamentIdAndSeed(tournament.getId(), chosenSeed)) {
            throw new SeedAlreadyUsedException(chosenSeed);
        }
        return entries.save(new Entry(tournament.getId(), team.getId(), chosenSeed));
    }

    @Transactional
    public void removeEntry(Long organizerId, Long tournamentId, Long entryId) {
        Tournament tournament = draft(organizerId, tournamentId);
        Entry entry = entries.findByIdAndTournamentId(entryId, tournament.getId())
                .orElseThrow(EntryNotFoundException::new);
        entries.delete(entry);
    }

    @Transactional(readOnly = true)
    public List<EnteredTeam> listEntries(Long organizerId, Long tournamentId) {
        get(organizerId, tournamentId);
        return entriesOfTournament(tournamentId);
    }

    // ---------- used when the schedule is made ----------

    // The tournament of this organizer, but only while it is still a draft.
    @Transactional(readOnly = true)
    public Tournament getDraft(Long organizerId, Long tournamentId) {
        return draft(organizerId, tournamentId);
    }

    // The schedule exists, so the tournament is running and its setup is locked.
    @Transactional
    public void start(Long organizerId, Long tournamentId) {
        draft(organizerId, tournamentId).changeStatus(TournamentStatus.RUNNING);
    }

    // ---------- used by the other modules ----------
    // These do not check who the caller is. The other module has already checked who may see
    // the tournament, for example through one of its matches.

    @Transactional(readOnly = true)
    public Tournament getById(Long tournamentId) {
        return tournaments.findById(tournamentId).orElseThrow(TournamentNotFoundException::new);
    }

    // The tournaments that everybody may see: the ones that are not a draft any more.
    @Transactional(readOnly = true)
    public List<Tournament> listPublic() {
        return tournaments.findByStatusNotOrderByFirstKickoffDesc(TournamentStatus.DRAFT);
    }

    @Transactional(readOnly = true)
    public List<ChosenPitch> pitchesOfTournament(Long tournamentId) {
        Tournament tournament = getById(tournamentId);
        return tournamentPitches.findByTournamentId(tournamentId).stream()
                .map(chosen -> pitchService.get(tournament.getOrganizerId(), chosen.getPitchId()))
                .map(pitch -> new ChosenPitch(pitch.getId(), pitch.getName(), pitch.getLocationName()))
                .sorted(Comparator.comparing(ChosenPitch::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    // The entries of a team in all tournaments, for the matches of a team manager.
    @Transactional(readOnly = true)
    public List<Long> entryIdsOfTeam(Long teamId) {
        return entries.findByTeamId(teamId).stream().map(Entry::getId).toList();
    }

    @Transactional(readOnly = true)
    public List<EnteredTeam> entriesOfTournament(Long tournamentId) {
        Tournament tournament = getById(tournamentId);
        return entries.findByTournamentIdOrderBySeed(tournamentId).stream()
                .map(entry -> new EnteredTeam(entry.getId(), entry.getTeamId(),
                        teamService.getForOrganizer(tournament.getOrganizerId(), entry.getTeamId()).getName(),
                        entry.getSeed()))
                .toList();
    }

    // The last match is finished, so the tournament is finished.
    @Transactional
    public void finish(Long tournamentId) {
        getById(tournamentId).changeStatus(TournamentStatus.FINISHED);
    }

    // ---------- helpers ----------

    // The tournament of this organizer, but only while it is still a draft.
    private Tournament draft(Long organizerId, Long tournamentId) {
        Tournament tournament = get(organizerId, tournamentId);
        if (tournament.getStatus() != TournamentStatus.DRAFT) {
            throw new TournamentLockedException();
        }
        return tournament;
    }

    private record Details(TournamentFormat format, boolean doubleRound, OffsetDateTime firstKickoff,
                           int matchMinutes, int breakMinutes) {
    }

    private Details details(TournamentRequest request) {
        TournamentFormat format = parseFormat(request.format());
        boolean doubleRound = Boolean.TRUE.equals(request.doubleRound());
        if (doubleRound && format != TournamentFormat.LEAGUE) {
            throw new InvalidTournamentException("Only a league can have a double round");
        }
        if (request.firstKickoff() == null) {
            throw new InvalidTournamentException("The time of the first kick-off is missing");
        }
        int matchMinutes = request.matchMinutes() == null ? DEFAULT_MATCH_MINUTES : request.matchMinutes();
        int breakMinutes = request.breakMinutes() == null ? DEFAULT_BREAK_MINUTES : request.breakMinutes();
        if (matchMinutes < MIN_MATCH_MINUTES || matchMinutes > MAX_MATCH_MINUTES) {
            throw new InvalidTournamentException(
                    "A match must last between " + MIN_MATCH_MINUTES + " and " + MAX_MATCH_MINUTES + " minutes");
        }
        if (breakMinutes < MIN_BREAK_MINUTES || breakMinutes > MAX_BREAK_MINUTES) {
            throw new InvalidTournamentException(
                    "The break must last between " + MIN_BREAK_MINUTES + " and " + MAX_BREAK_MINUTES + " minutes");
        }
        return new Details(format, doubleRound, request.firstKickoff(), matchMinutes, breakMinutes);
    }

    private TournamentFormat parseFormat(String format) {
        if (format == null) {
            throw new InvalidTournamentException("The format is not valid. Use LEAGUE or KNOCKOUT");
        }
        try {
            return TournamentFormat.valueOf(format.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new InvalidTournamentException("The format is not valid. Use LEAGUE or KNOCKOUT");
        }
    }

    private String cleanName(String name) {
        if (name == null || name.isBlank()) {
            throw new InvalidTournamentException("The name must not be empty");
        }
        String clean = name.trim();
        if (clean.length() > MAX_NAME_LENGTH) {
            throw new InvalidTournamentException("The name must have at most " + MAX_NAME_LENGTH + " characters");
        }
        return clean;
    }

    private int checkSeed(int seed) {
        if (seed < 1) {
            throw new InvalidTournamentException("The seed must be 1 or more");
        }
        return seed;
    }
}
