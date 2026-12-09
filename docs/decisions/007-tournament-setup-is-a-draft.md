# Decision record 007: a tournament is set up as a draft

Status: accepted
Date: 9 December 2026

## 1. Context

A tournament needs several things before a match can be scheduled: its details, the pitches where it is played, and the teams that take part. The schedule is calculated from these. If the organizer could still change them after the schedule exists, the schedule would no longer fit them. A team could be removed while it has matches, or a pitch could disappear while matches are planned on it.

Teams and pitches also belong to the organizer for longer than one tournament, and I have to decide how a tournament and its teams and pitches depend on each other.

## 2. Decision

**1. A tournament has a status.** It starts as `DRAFT`. When its schedule is made, it becomes `RUNNING`, and when its last match is finished, it becomes `FINISHED`. The status is stored with the tournament, and the database accepts only these three values.

**2. Everything that the schedule depends on can only change in a draft.** The details of the tournament, the pitches that it uses, the teams that take part, and the deletion of the tournament are only allowed while it is a draft. After that, the answer is 409 (conflict) with the message that the tournament has started.

**3. The organizer chooses among their own pitches and teams.** A tournament uses `TOURNAMENT_PITCH` rows, which link it to pitches, and `ENTRY` rows, which link it to teams. A pitch or a team of another organizer is not found (404), as in decision record 005.

**4. A team plays in one unfinished tournament at a time.** The service refuses to enter a team that is already in another tournament that is not `FINISHED`. When the first tournament is finished, the team is free again.

**5. Seeds are numbers.** Every entry has a seed, unique in the tournament and at least 1. Without a given seed, a team gets the next free number. The seed decides who gets a bye in a knockout, so the organizer can change the order.

**6. Things that are in use cannot be deleted.** The database refuses to delete a pitch that a tournament uses or a team that is entered in one. The services catch the refusal and answer 409 with a clear message. Deleting a draft tournament deletes its pitch choices and its entries together with it (`on delete cascade`).

**7. The rules about time have limits.** A match lasts between 10 and 180 minutes and a break between 0 and 120 minutes. The defaults are 90 and 15. A double round is only allowed in a league. The database checks all of this too.

## 3. Alternatives I considered

**A. Allow changes while the tournament runs and recalculate.** It would be more flexible. I rejected it because removing a team or a pitch would change or cancel matches that already have events and results, and this could change a table that spectators have seen.

**B. Let a team play in several tournaments at the same time.** It would be simpler to check. I rejected it because the same players would then be needed in two places, and my domain model has the rule that a team is in only one unfinished tournament.

**C. Delete in cascade, so that deleting a pitch or a team removes it from tournaments.** It is convenient, but it would silently change the tournaments. The organizer should first remove the team from the tournament on purpose.

## 4. Consequences

**Good:**
- The schedule can rely on the teams, the pitches and the times, because they cannot change after it is made.
- The statuses give the next slices a clear starting point: making the schedule moves a draft to running.
- The refusals have messages that tell the organizer what to do.

**Costs and risks:**
- A mistake in a running tournament, such as a wrong team, cannot be corrected through the setup. The organizer would have to start again, and a correction of results is a planned extension.
- The module `tournaments` uses the services of `pitches` and `teams`, so a change in them can affect it. The direction is one way, and `pitches` and `teams` do not know `tournaments`, so there is no cycle. That is why they cannot check a tournament before a delete, and why they rely on the database refusal instead.
- After a database refusal, the transaction in which it happened cannot be used any more. This is normal in a request, because each request has its own transaction, and I keep it in mind when I write tests.

## 5. Related documents

- `docs/architecture/04-domain-model.md`: the entities TOURNAMENT, TOURNAMENT_PITCH and ENTRY, and rules 3 and 4.
- `docs/decisions/005-conventions-for-endpoints-that-own-data.md`: why another organizer's data is not found.
- `docs/architecture/05-code-map.md`: where the code of this decision is.
