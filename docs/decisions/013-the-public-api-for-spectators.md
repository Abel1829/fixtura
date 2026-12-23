# Decision record 013: the public API for spectators

Status: accepted
Date: 15 December 2026

## 1. Context

Spectators are the largest group of users, and they have no account. They want to see which tournaments exist, the matches with their times and pitches, the live score of a match with its events, the league table and the knockout bracket. Everything else in Fixtura needs a login and a role.

This is the one part of the application that is open to everybody, so it is also the part where a mistake can show something that must stay private: an unfinished tournament, the organizer, the referee, an email address. It also has to cope with many people asking at the same moment, for example during a final.

## 2. Decision

**1. The public addresses are separate and only read.** They all start with `/api/public` and use only `GET`. The security configuration opens exactly this: `GET /api/public/**`. Everything else, and every other method, still needs a valid token. A `POST` to a public address is refused as unauthorized.

**2. A tournament is public when it is not a draft any more.** A draft is still being set up, and spectators should not see half finished work. For spectators a draft does not exist: it is not in the list, and every address for it answers 404, the same as for a tournament that does not exist. When the organizer makes the schedule, the tournament becomes public.

**3. The public answers have their own shape.** They are separate records, not the internal ones. They show names, times, pitches with their place, scores and events. They never show the organizer, the referees, the team managers, the owner of a pitch, or any email or password. A test checks that these fields do not appear.

**4. The addresses.**
- `GET /api/public/tournaments` lists the public tournaments
- `GET /api/public/tournaments/{id}` shows a tournament with its teams and pitches
- `GET /api/public/tournaments/{id}/matches` lists its matches with their scores
- `GET /api/public/tournaments/{id}/standings` shows the league table
- `GET /api/public/tournaments/{id}/bracket` shows a knockout by round, with the names Round of 16, Quarter-finals, Semi-finals and Final
- `GET /api/public/matches/{id}` is the live view of a match: its score and its events
- `GET /api/public/live` lists the matches that are being played now

**5. The live view is read by asking again.** The website asks again every few seconds. This is called polling. There is no open connection per spectator. It is the way that the characteristics document chose for a local tournament.

**6. An answer may be kept for three seconds.** Every public answer says `Cache-Control: max-age=3, public`. A browser, or any server between the browser and the application, may reuse the answer for three seconds. If hundreds of spectators ask during a final, most of the questions are answered without a database query. This is the caching that my elasticity target relies on. Three seconds is short enough for a live score.

**7. The scores are counted for many matches at once.** A small service reads the events of all the matches of a request in one query and the teams of each tournament once, so a table or a list of matches with 2,016 matches does not need thousands of queries. The league table uses the same service.

## 3. Alternatives I considered

**A. Show the same data as the organizer, with a flag for hiding fields.** It is less code. I rejected it because a new field in an internal record would then appear in public by default. With separate records, a field is public only when I add it.

**B. Make drafts public too.** It would let spectators see a tournament early. I rejected it because the organizer is still choosing the pitches and teams, and a tournament that changes in front of the spectators is confusing.

**C. A public flag on each tournament, chosen by the organizer.** It would give the organizer control, for example for a private tournament. It is a good extension, but it needs a new field, screens and tests, and the rule that a tournament is public once it is scheduled is simple and enough.

**D. Push every change to the spectators with WebSockets or server-sent events.** The score would arrive at once. I rejected it because it needs an open connection per spectator and more infrastructure, and a delay of a few seconds is fine for a local tournament.

## 4. Consequences

**Good:**
- Spectators can follow everything without an account, and nothing private is on these addresses.
- The part that is open to everybody is small, easy to review, and covered by a test for each address and each rule.
- The load of many spectators is lowered by the short cache, with no extra software.

**Costs and risks:**
- A score can be up to three seconds old in a browser that kept the answer. This is the price of the cache.
- Every public address is open, so it can be asked many times. A limit on the number of requests is not part of this version.
- The names of players, teams and the places of the pitches are public as soon as the tournament is scheduled. Players who do not want their name shown are not handled. A private tournament is a planned extension.
- A public flag per tournament, and a page for one team with its players, are planned extensions.

## 5. Related documents

- `docs/architecture/01-architecture-characteristics.md`: responsiveness and elasticity targets, and polling instead of a push.
- `docs/architecture/04-domain-model.md`: rule 13 on who sees what.
- `docs/decisions/003-authentication-with-signed-tokens.md`: the addresses that are not open.
- `docs/architecture/05-code-map.md`: where the code of this decision is.
