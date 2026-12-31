# Decision record 016: news and the matches of a day

Status: accepted
Date: 27 December 2026

## 1. Context

The public pages should work like a score site. A spectator opens one page, sees the matches of the day grouped by competition, can jump to another day, and reads the news that the organizer writes. Two things were missing in the application. There was no news at all, and the public pages could only list the matches of one tournament, so a page of one day for all tournaments was not possible.

## 2. Decision

**1. News is a small module of its own.** The `news` module has one table, one entity, one service and one controller, like the other modules. A post has a title, a text and an optional tournament. It depends on the tournaments module only to check that the tournament belongs to the same organizer, and it holds the tournament as an id.

**2. Only organizers write, and only their own posts.** The rule `hasRole('ORGANIZER')` is on the controller class, and the owner comes from the signed token, as in decision records 004 and 005. Another organizer gets 404 for a post that is not theirs. A post that points to the tournament of another organizer is refused with 400.

**3. Posts are public at once.** There is no draft state for news. An organizer who wants to take a post back deletes it. This keeps the module small, and the news of a local tournament is short and quick.

**4. The public news does not show the author.** This is the same rule as for the rest of the public pages. The tournament of a post is named only when spectators can see that tournament, so a post about a draft does not give its name away.

**5. The scores page asks for a period and not for a date.** `GET /api/public/matches?from=&to=` takes two ISO date-times, and the website sends the start and the end of the day in the time of the visitor. A date alone would need the server to know the time zone of every visitor. The period must be forward and at most 62 days, so nobody can ask for every match with one request.

**6. Following a competition is kept in the browser.** The star on the public pages stores the ids of the competitions in the browser of the visitor. Spectators have no account, so there is nothing to store on the server, and no personal data is collected.

## 3. Alternatives I considered

**A. News inside the tournaments module.** It saves a package. I rejected it because news can also be general, with no tournament, and the tournaments module is already the largest.

**B. A draft and a published state for news.** It is closer to a real newsroom. I rejected it because it needs a second screen and more rules for a feature that I judged small.

**C. A date parameter for the day.** It is easier to read. I rejected it because of the time zone problem above.

**D. Favourites in the database.** It would work on several devices. I rejected it because it needs accounts for spectators, which the system deliberately does not have.

## 4. Consequences

- The scores page shows a match with its status (first half, half-time, second half, full time), but not the minute that is running. The application does not store a clock, and I kept it that way.
- A visitor loses the followed competitions when they change the browser or clear its data.
- News has no pictures, no categories and no search. These are possible later extensions.
- The public pages keep the short cache of the other public endpoints, so a new post can take a few seconds to appear.
