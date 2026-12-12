package com.fixtura.backend.matches;

import com.fixtura.backend.identity.UserService;
import com.fixtura.backend.pitches.Pitch;
import com.fixtura.backend.pitches.PitchService;
import com.fixtura.backend.tournaments.Tournament;
import com.fixtura.backend.tournaments.TournamentRequest;
import com.fixtura.backend.tournaments.TournamentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// These tests check the rules that the database itself enforces for matches.
// Each test has at most one refusal by the database, because after a refusal the transaction cannot be used.
@SpringBootTest
@Transactional
class MatchRepositoryTest {

    private static final OffsetDateTime START = OffsetDateTime.parse("2027-01-02T10:00:00+01:00");

    @Autowired
    private MatchRepository matches;

    @Autowired
    private UserService userService;

    @Autowired
    private PitchService pitchService;

    @Autowired
    private TournamentService tournamentService;

    private Long tournamentId;
    private Long pitchId;
    private Long otherPitchId;

    @BeforeEach
    void createATournamentAndTwoPitches() {
        Long anna = userService.registerOrganizer("anna@example.com", "secret-password", "Anna").getId();
        Pitch pitch = pitchService.create(anna, "Pitch 1", "Campo Rigamonti");
        Pitch otherPitch = pitchService.create(anna, "Pitch 2", "Campo Rigamonti");
        Tournament tournament = tournamentService.create(anna,
                new TournamentRequest("Winter Cup", "LEAGUE", false, START, null, null));
        tournamentId = tournament.getId();
        pitchId = pitch.getId();
        otherPitchId = otherPitch.getId();
    }

    @Test
    void refusesTwoMatchesThatOverlapOnOnePitch() {
        matches.saveAndFlush(match(pitchId, START, START.plusMinutes(90)));

        assertThatThrownBy(() -> matches.saveAndFlush(match(pitchId, START.plusMinutes(60), START.plusMinutes(150))))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void allowsAMatchToStartExactlyWhenTheOtherOneEnds() {
        matches.saveAndFlush(match(pitchId, START, START.plusMinutes(90)));

        Match next = matches.saveAndFlush(match(pitchId, START.plusMinutes(90), START.plusMinutes(180)));

        assertThat(next.getId()).isNotNull();
    }

    @Test
    void allowsTwoMatchesAtTheSameTimeOnTwoPitches() {
        matches.saveAndFlush(match(pitchId, START, START.plusMinutes(90)));

        Match other = matches.saveAndFlush(match(otherPitchId, START, START.plusMinutes(90)));

        assertThat(other.getId()).isNotNull();
    }

    @Test
    void refusesAMatchThatEndsBeforeItStarts() {
        assertThatThrownBy(() -> matches.saveAndFlush(match(pitchId, START.plusMinutes(90), START)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void tellsWhetherAPitchIsUsedInsideAPeriod() {
        matches.saveAndFlush(match(pitchId, START, START.plusMinutes(90)));

        assertThat(matches.pitchesAreUsed(java.util.List.of(pitchId), START.minusMinutes(30), START.plusMinutes(10))).isTrue();
        assertThat(matches.pitchesAreUsed(java.util.List.of(pitchId), START.plusMinutes(90), START.plusMinutes(180))).isFalse();
        assertThat(matches.pitchesAreUsed(java.util.List.of(otherPitchId), START, START.plusMinutes(90))).isFalse();
    }

    private Match match(Long pitch, OffsetDateTime startsAt, OffsetDateTime endsAt) {
        return new Match(tournamentId, pitch, null, null, 1, startsAt, endsAt);
    }
}
