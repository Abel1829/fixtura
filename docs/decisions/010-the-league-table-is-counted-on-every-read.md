# Decision record 010: the league table is counted on every read

Status: accepted
Date: 12 December 2026

## 1. Context

A league table shows, for every team, the matches played, won, drawn and lost, the goals for and against, the goal difference and the points. These numbers come from the finished matches, and in the end from the goal events. The table has to be right as soon as a match is finished, and it must never be possible to type a number into it, because it would then disagree with the matches.

I have to decide whether the table is stored and updated when a match finishes, or counted when it is asked for.

## 2. Decision

**1. In the monolith the table is counted every time it is read.** `StandingsService` reads the finished matches of the tournament and their events, counts the score of each match with the same `ScoreCalculator` that shows the live score, and gives the results to `StandingsCalculator`. Nothing is stored. As soon as the referee ends a match, the next read of the table includes it.

**2. The counting is a separate class without dependencies.** `StandingsCalculator` only knows teams and results. A win gives 3 points, a draw 1 and a defeat 0. The teams are ranked by points, then by goal difference, then by goals scored, and at last by name, ignoring capitals, so that the order is always the same.

**3. Only finished matches count.** A match that is still being played, or not started, does not change the table. Teams without a finished match are shown with zeros.

**4. Only a league has a table.** A knockout has a bracket, not a table, and a request for the table of a knockout is refused.

**5. The distributed version stores the table.** The results worker counts it with the same class and saves the rows, so that the public pages can read them without counting. The worker counts from all finished matches every time, so a message that arrives twice gives the same table.

## 3. Alternatives I considered

**A. Store the table and update it when a match finishes.** Reading would be faster. I rejected it for the monolith because two things would have to be kept in step: the matches and the table. A missed update, a removed event or a later correction would leave a wrong table until someone noticed. That is exactly the kind of problem my first characteristic, data consistency, tries to prevent.

**B. A database view that counts the table in SQL.** It would also be always right. I rejected it because the ranking rules and the score counting would then exist twice, once in SQL and once in Java, and the pure Java classes are easy to test for all cases.

**C. Count the goals directly from the events of all matches in one query.** It is possible, but the scores of own goals need the teams of both sides, so the work would end up as the same code in a more complex form.

## 4. Consequences

**Good:**
- The table cannot disagree with the matches. There is no second copy.
- The ranking rules live in one small class, and I tested them with hand-computed examples and with more than a thousand random leagues for the properties that must always hold: the points, the goals for and against, and the order.
- The same class can serve the monolith and the distributed version, which makes the comparison between the two fair.

**Costs and risks:**
- Every read counts again. For a league of 64 teams, the table needs the events of up to 2,016 finished matches. This is acceptable for the expected use, and the public pages can keep the answer for a few seconds, as in the characteristics document. In the distributed version the stored rows remove this cost.
- Teams that are exactly equal in points, goal difference and goals scored are ordered by name. A professional competition would look at the matches between these teams first. Head-to-head results are a planned extension.
- The position is a plain order. Two teams that are equal in everything still get different positions.

## 5. Related documents

- `docs/architecture/04-domain-model.md`: the entity STANDING_ROW and rule 10.
- `docs/decisions/009-live-matches.md`: the score that this table is counted from.
- `docs/architecture/03-c4-containers.md`: the difference between the monolith and the distributed version.
- `docs/architecture/05-code-map.md`: where the code of this decision is.
