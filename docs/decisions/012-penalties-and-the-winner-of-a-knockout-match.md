# Decision record 012: penalties and the winner of a knockout match

Status: accepted
Date: 14 December 2026

## 1. Context

In a knockout there is no draw. Somebody has to go to the next round, and in the end somebody has to be the champion. When the goals are level after the second half, football decides with a penalty shoot-out. When a knockout match is finished, the winner has to be placed into the empty place of the next match that the bracket already has (decision record 011), and when the final is finished, the tournament is over.

I have to decide who records the shoot-out, when, what is checked, and what happens when something is recorded that later becomes wrong, for example a goal that is removed or added after the shoot-out was entered.

## 2. Decision

**1. The referee records the result of the shoot-out, as two numbers.** It is a request on the match (`PUT /api/matches/{id}/penalties`) with the penalties scored by the home team and by the away team. The details of the single kicks are not recorded. This matches how a result is shown in a table of results, and it needs no new events.

**2. It can only be recorded in a knockout match, in the second half, while the match is level.** The match must be in the second half, because the shoot-out comes after the normal time and before the match ends. If the score is not level, there is nothing to decide, and the request is refused.

**3. The two numbers must be different, between 0 and 30.** A shoot-out has a winner. The database checks it too, as the last safety net: the two numbers are given together, or none, they are in the range, and they are different.

**4. A level knockout match cannot end without penalties.** When the referee ends the match, the service counts the score. If it is level and no penalties were recorded, the match does not end, and the answer is 409 with a clear message.

**5. Old penalties are forgotten when the match stops being level.** The referee can still remove or add events in the second half. If the score is no longer level when the match ends, the penalties that were recorded earlier are deleted, and the goals decide the winner.

**6. The winner is decided by one small class.** `KnockoutWinner` takes the goals and the penalties and gives the side that wins: the team with more goals, or if they are level, the team with more penalties. It refuses a level match without a shoot-out and a shoot-out without a winner.

**7. The winner is placed into the next match when the match ends.** The next match knows its place (home or away) for the winner. Because the match status and the placing happen in one transaction, a match cannot be finished without its winner moving forward.

**8. The final makes the tournament finished.** When the last match of the tournament is finished, the tournament is finished. In a knockout this is the final, and its winner is the champion. The teams are free to enter other tournaments after that.

## 3. Alternatives I considered

**A. Record every kick of the shoot-out as an event.** It would show the whole shoot-out. I rejected it because it needs more rules (the order, the end of the shoot-out, sudden death), and the result alone is enough for the bracket and the public pages.

**B. A draw decided by the organizer.** It would be quick. I rejected it because the organizer must not take part in the results.

**C. Decide the winner by a rule, such as the higher seed.** It is used by some competitions in special cases. I rejected it because football decides with penalties, and the seed rule would feel wrong to the teams.

**D. Keep the penalties even when the score changed.** It would be simpler. I rejected it because the winner would then be wrong in a case where a goal was entered later, and the data would disagree with itself.

## 4. Consequences

**Good:**
- A knockout is complete: it starts from the bracket, moves the winners forward, handles level matches, and ends with a finished tournament.
- The rules are small, and a test plays knockouts of 2, 3, 4, 5, 6, 8 and 13 teams to the end, including the byes, and checks that every match is played exactly once.
- The winner moves forward in the same transaction as the end of the match, so the bracket cannot be left in a half way state.

**Costs and risks:**
- The kicks of the shoot-out are not recorded, only its result. Cards in a shoot-out do not exist.
- A wrong result of a finished match cannot be corrected, and the winner is already in the next match. A correction by a disciplinary officer is a planned extension and would need to undo the next match.
- The extra time is not part of the model. A level match goes straight from the second half to the penalties. Extra time is a planned extension.
- The champion is the winner of the final. It is shown by the final match and by the finished tournament. A separate field for the champion is not needed now.

## 5. Related documents

- `docs/architecture/04-domain-model.md`: rules 11 and 12 and the entity MATCH.
- `docs/decisions/011-the-knockout-bracket.md`: the bracket that the winners move through.
- `docs/decisions/009-live-matches.md`: the status flow of a match.
- `docs/architecture/05-code-map.md`: where the code of this decision is.
