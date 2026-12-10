# Decision record 008: the league schedule is made with the circle method

Status: accepted
Date: 10 December 2026

## 1. Context

Once the organizer has chosen the teams and the pitches of a league, Fixtura has to decide who plays whom, in which round, at what time and on which pitch. The schedule has to satisfy my consistency rules: a team plays at most once at a time, a pitch hosts at most one match at a time, and every pair of teams meets the right number of times. It also has to be made quickly, because my responsiveness target is that a schedule for 64 teams, which is 2,016 matches, takes less than ten seconds.

## 2. Decision

**1. The pairs come from the circle method.** The teams are numbered in the order of their seeds. The first team stays in its place, and the others move one place round the circle after every round. In each round the team at the top plays the team at the bottom, the second plays the second from the bottom, and so on. With an odd number of teams an empty place is added, and the team that meets it rests in that round. This gives every team one match in every round, and every pair meets exactly once. A double round repeats all the rounds with home and away swapped.

**2. Home and away are balanced.** The team in the first place changes between home and away from round to round, and the other places alternate with their position. I checked it for 2 to 64 teams. With an even number of teams, no team has more than one home match more than away matches. With an odd number, the difference is at most two. In a double round it is exactly zero.

**3. The matches are placed in slots.** A slot lasts as long as a match plus the break. Each pitch hosts one match per slot. A round starts in a new slot, and its matches fill the pitches one after another and then the next slot. In one round a team plays only once, so a team is never in two matches in the same slot, and a pitch never gets two matches in one slot.

**4. The two steps are separate, pure classes.** `LeagueScheduler` knows only numbers, and `SlotPlanner` knows only slots. Neither uses the database or Spring, so they are tested in a moment, and they would also work for another sport.

**5. The schedule is made once, in one transaction.** `ScheduleService` makes the matches and moves the tournament from draft to running. If anything fails, nothing is saved. After that the setup of the tournament is locked, as in decision record 007.

**6. A pitch is not double-booked.** Two tournaments of one organizer can choose the same pitch. Before saving, the service refuses a schedule if one of its pitches is used by any match in the period of the new schedule, with the message that another tournament uses it. This is stricter than needed, since it looks at the whole period and not at each match, but it is simple and safe.

**7. The database has the last word.** The table of matches has an exclusion constraint: two matches on the same pitch cannot have overlapping times, and a match may start when the other ends. Even a mistake in the code cannot create a double booking.

## 3. Alternatives I considered

**A. Draw the pairs by trying them randomly and checking.** It is easy to write, but it can take long or fail for many teams, and it gives a different result each time. The circle method is exact and always finishes.

**B. Place each match in the first free slot of any pitch (a greedy placement).** It could fill the day more tightly. I rejected it because the rounds would mix, and a team could play twice in a row with no break while another waits. Starting each round in a new slot is easier to explain and to check.

**C. Check overlaps only in the code, without the database constraint.** It would avoid the extension of the database. I rejected it because my first characteristic is data consistency, and a rule that the database enforces holds even when a later change of the code forgets it.

**D. Check each match against the others on its pitch, instead of the whole period.** It would allow two tournaments to share a pitch in the gaps. I rejected it for now, because it needs a query for every match, and 2,016 queries would slow the schedule down.

## 4. Consequences

**Good:**
- The schedule is correct by construction, and the properties are tested for all sizes from 2 to 64 teams.
- It is fast, because the pairing and the placement are only a few loops, and the matches are saved at once.
- The two pure classes can be explained on a board, which suits the presentation.

**Costs and risks:**
- The schedule is fixed and not balanced for the rest time of a team. A team can play in the last slot of a round and in the first slot of the next, with only the break between them. The rest time between matches is a planned extension.
- A round with an odd number of matches leaves one pitch empty in its last slot, so the schedule is slightly longer than the shortest possible.
- With an odd number of teams, the home and away difference can be two.
- The strict pitch check can refuse two tournaments that would fit in the gaps. The organizer can move the first kick-off to solve it.
- The database extension (`btree_gist`) is needed. The Docker image of PostgreSQL includes it.
- Only the league is scheduled now. The knockout has its own logic, with byes and advancing winners, in the next step.

## 5. Related documents

- `docs/architecture/04-domain-model.md`: the entity MATCH and rule 1.
- `docs/decisions/007-tournament-setup-is-a-draft.md`: the draft that this schedule closes.
- `docs/architecture/05-code-map.md`: where the code of this decision is.
