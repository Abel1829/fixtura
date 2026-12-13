# Decision record 009: live matches, events and the derived score

Status: accepted
Date: 12 December 2026

## 1. Context

The center of a football system is the match itself. While it is played, a referee records what happens, spectators follow it, and at the end the result is final. I studied how professional live data works: the events are entered by one trained person while the match is played, they are shown at once, and the result is final at full time. A check by another person is not part of the live flow, and corrections are an exception.

I have to decide who may do what with a match, how the status of a match moves, how the score is known, and what happens when the referee makes a mistake.

## 2. Decision

**1. The organizer assigns the referee, and only the referee plays the match.** The organizer chooses one of their own referees for each match, while the match is still scheduled. A referee cannot be in two matches whose times overlap, in any tournament. After the referee is chosen, the organizer can only look at the match. The organizer never records events and never moves the status. This keeps the rule that the person who sets up a competition does not take part in its results.

**2. A match has five statuses, and only the referee moves it, one step at a time.** The order is scheduled, first half, half-time, second half, finished. A status cannot be skipped, repeated or undone. The order is written once, in the `MatchStatus` list, and tested without starting the application.

**3. Events are recorded only while the ball is in play.** That means in the first half and in the second half. An event is a goal, an own goal, a yellow card, a red card or a substitution, with the minute and the added minutes. The service checks that:
- the player plays in one of the two teams of the match
- a player who was sent off or substituted takes no further part
- a substitution has two different players of the same team: the one who goes off and the one who comes on
- the minute is between 0 and 130, and the added minutes between 0 and 30

A second yellow card for the same player in one match also records a red card.

**4. The score is never stored.** It is counted from the goal events every time the match is shown. A goal counts for the team of the player, an own goal counts for the other team. Each event stores the team of its player at the moment it was recorded, so counting needs no lookups. The counting is a small class without any dependencies, tested for all cases.

**5. The referee can take away an event that was entered by mistake, but only while the match is in play.** After the half-time whistle, the events are no longer changed.

**6. The last finished match finishes the tournament.** When the referee ends a match and no other match of the tournament is open, the tournament becomes finished, and its teams can enter other tournaments.

**7. Everything is checked on the server and nobody else's data is revealed.** A referee who is not assigned to a match, and an organizer who does not own it, get "not found". The role rules are on the controller, and the checks of who reaches which match are in the service, as in decision records 004 and 005.

## 3. Alternatives I considered

**A. Store the score in the match.** It would be faster to read, but then the score and the events could disagree after a removal or a mistake. With a derived score they can never disagree.

**B. Let the organizer approve each result.** I tried this idea and dropped it. An organizer with many tournaments cannot check every match, and professional live data does not work like that.

**C. Let the organizer also record events.** It would help a small tournament with one person. I rejected it because it breaks the separation between the person who organizes and the person who records the result.

**D. Allow going back to an earlier status.** It would forgive a click by mistake. I rejected it because spectators would see a match jump back, and a correction after the match belongs to a later extension with a reason and a record.

**E. Push every event to the spectators at once.** It is faster, but it needs open connections and more infrastructure. Reading the match every few seconds is enough for a local tournament, and it is described as my chosen approach in the characteristics document.

## 4. Consequences

**Good:**
- The match is simple to explain and to test: five statuses, a few checks on events, a score that is only counting.
- The score is always right, because there is nothing to keep in step.
- The pure parts (status order and score counting) run in a moment and cover all cases.

**Costs and risks:**
- The score is counted on every read. With a few dozen events per match this is cheap.
- A mistake in the last minutes cannot be removed after the half-time or the end. A correction after the end is a planned extension for a disciplinary officer, with a reason.
- A removed event is only deleted for now. The record of who removed what comes with the audit log.
- Substitutions and cards are not limited by a match sheet yet. The number of substitutions and the squad of the match are planned extensions.
- The minute is typed by the referee. A running clock is not part of this version.
- The standings are not calculated yet. They are the next step and they are counted from the finished matches.

## 5. Related documents

- `docs/architecture/04-domain-model.md`: the entities MATCH and MATCH_EVENT and rules 1, 7, 8, 9 and 12.
- `docs/decisions/004-role-checks-on-controller-methods.md` and `docs/decisions/005-conventions-for-endpoints-that-own-data.md`.
- `docs/architecture/05-code-map.md`: where the code of this decision is.
