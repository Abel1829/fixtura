# Decision record 011: the knockout bracket is made at once

Status: accepted
Date: 13 December 2026

## 1. Context

A knockout is a tournament in which the winner of each match goes to the next round, and the loser is out. When the organizer makes the schedule, only the first round can be played with known teams. The teams of the later rounds depend on the results that do not exist yet. At the same time, the spectators and the referees need to see the whole tournament from the start: when and where the semi-finals and the final are played.

The number of teams is often not a power of two (2, 4, 8, 16 and so on), so the bracket needs places that stay empty. Besides, the best teams should not meet too early, and they should be helped when the bracket is not full.

I first made the league (decision record 008). The knockout needs its own logic for the pairs, but it can use the same way of placing matches in time and on pitches.

## 2. Decision

**1. The whole bracket is made at once, when the schedule is made.** All the matches of all the rounds are saved with their time and their pitch. A later match starts with empty places for the teams that are not known yet, and each match knows where its winner goes (`next_match_id` and `next_match_slot`, home or away). The final has no next match.

**2. The pairs come from the seeds.** The teams are ordered by their seeds. The bracket has room for the next power of two. With 8 places the first round is 1 against 8, 4 against 5, 2 against 7 and 3 against 6. So the best seeds meet the weakest ones first, and seeds 1 and 2 can only meet in the final. This is the order that big tournaments use, and it is made by a short rule: every new round of the construction pairs each seed with the sum of the places plus one, minus the seed.

**3. The best seeds get the byes.** The places that stay empty are the highest numbers, so they are paired with the best seeds. A team with a bye does not play in the first round and enters the bracket at the second round. The first round only has the matches between two real teams. A knockout of n teams always has exactly n minus 1 matches.

**4. The bracket is a separate class without dependencies.** `KnockoutBracket` only knows numbers and gives the list of matches with the seeds that are already known and the place of the next match. It is tested without starting the application.

**5. The time and the pitches use the same planner as the league.** The planner puts the matches of each round in slots and starts a round in a new slot. Because a round starts after the one before it, a team that wins plays its next match later. The only difference from the league is that the number of matches of each round comes from the bracket.

**6. The last round is saved first.** A match needs the id of the match that comes after it, so the matches are saved from the final backwards.

**7. A match without both teams cannot be played.** The referee cannot start it, and it is shown with no score and no events. When the winners are known, the teams are filled in (this is the next step of the project).

## 3. Alternatives I considered

**A. Make only the first round, and make each next round when the previous one is finished.** It is simpler at the start. I rejected it because the later rounds would have no time or pitch until then, a pitch could be taken by another tournament, and the spectators could not see the whole bracket.

**B. Give the byes to random teams.** It is fair in a draw. I rejected it because the seeds exist to reward the better teams, and a draw would need extra input.

**C. Put the byes in the first round as matches with a missing team.** The bracket would be a perfect tree. I rejected it because it creates matches that are never played, and these would need to be hidden in every list.

**D. A separate place-by-place structure to store the bracket.** I rejected it because a match with a link to the next match is enough. It reuses the table and the rules of the matches.

## 4. Consequences

**Good:**
- The whole bracket is visible from the start, with times and pitches.
- The logic of the bracket is small, and I tested it for every size from 2 to 64 teams: every team is known exactly once, every place is filled exactly once, the best seeds get the byes, and every match has a correct next match.
- The league and the knockout share the planner, so the rule that a pitch cannot host two matches at the same time is the same for both.

**Costs and risks:**
- The knockout is only half done by this step. The matches can be played, but the winners do not move forward, and a level score cannot be decided. The next step adds the penalties and the advancement.
- A bye team plays its first match at the second round, so it has a rest of one round. This is the normal advantage of the best seeds.
- The matches of a round are placed one after another on the pitches. The schedule can be longer than necessary when a round has an odd number of matches.
- There is no match for the third place. It is a planned extension.

## 5. Related documents

- `docs/architecture/04-domain-model.md`: section 4.2 and the entity MATCH.
- `docs/decisions/008-league-schedule-with-the-circle-method.md`: the league schedule that shares the planner.
- `docs/architecture/05-code-map.md`: where the code of this decision is.
