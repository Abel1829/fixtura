# Decision record 002: the scope is a local tournament

Status: accepted
Date: 27 November 2026

## 1. Context

A system for running football competitions can be very large. Professional competitions have match sheets that are handed in before a deadline, suspensions after cards, a disciplinary body that corrects results, protests, forfeits, extra time and groups followed by a knockout. I work alone, I have until 10 January 2027, which is about 90 hours, and I am new to React. I have to decide what Fixtura is, so that I can finish it completely and correctly.

## 2. Decision

**1. Fixtura is a system for a local tournament organizer.** An organizer creates a tournament in one of two formats: a league, in which everyone plays everyone once or twice, or a knockout, in which the winner of each match goes through. These two formats are the core of a local tournament, and they contain the interesting logic: the schedule, the table, the bracket with byes, and penalties.

**2. There are four kinds of users.** The organizer sets everything up. The referee records the match. The team manager looks after one team and its players. The spectator reads the public pages and has no account.

**3. The organizer never touches results.** Only the referee of a match records its events and ends it, and the result is final at full time. The person who sets up a tournament cannot change its outcome.

**4. Teams have no home ground.** A tournament is played on pitches that the organizer chooses for it. "Home" and "away" only say which team is listed first.

**5. The professional mechanisms are designed and not built.** Match sheets, suspensions, a disciplinary officer who corrects results, protests, forfeits, postponed matches, extra time, groups followed by a knockout and head-to-head tie-breaks are written in the section "Planned extensions" of the domain model. The model is made so that they can be added without changing what exists.

**6. The first version supports football only.** The rules of football are kept in a few classes so that other sports can be added later, but no other sport is built.

## 3. Alternatives I considered

**A. The full professional model.** It has about 17 entities. It is closer to a real competition. I rejected it because I could not build it, test it and build the website in the time I have. A smaller system that is correct is better than a big one that is half finished.

**B. League only.** It is the simplest. I rejected it because a local tournament often ends with a knockout, and the bracket, the byes and the penalties are where most of the learning is.

**C. The organizer approves each result.** It looks safe. I rejected it because an organizer with many tournaments cannot check every match, and it gives the organizer power over the results, which decision 3 forbids.

**D. A separate role that corrects results.** It is how real competitions work, and it is the first extension I would add. I rejected it for now because of the time.

## 4. Consequences

- A result cannot be corrected after the referee ends the match. If the referee made a mistake, it can only be removed while the ball is in play.
- A small tournament in which one person does everything needs two accounts, one for the organizer and one for the referee. The system enforces the separation, and this is the price.
- The documents describe more than the code does. Every document that describes a planned extension says so, and the code map lists only what is built.
- The work fits in about 85 of the 90 hours, and the last hours are for the website, the distributed version and the presentation.
