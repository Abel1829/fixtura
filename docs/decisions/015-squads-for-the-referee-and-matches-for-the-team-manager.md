# Decision record 015: squads for the referee and matches for the team manager

Status: accepted
Date: 20 December 2026

## 1. Context

Building the website showed two things that the application could not do yet. A referee records a goal or a card for a player, but a referee has no way to see the players of the two teams: the player addresses are only open to organizers and team managers, and the match shows only the names of the teams. A team manager should see the matches and results of their own team, as the domain model says, but there was no address for it.

I have to decide where these two addresses belong, who may use them, and what they show.

## 2. Decision

**1. The referee gets one address for the squads.** `GET /api/matches/{id}/squads` shows the players of both teams of a match, with the id, the name and the shirt number, ordered by shirt number, and the id and name of each team. It is only for the referee of that match.

**2. The check is in the service, and the player service stays closed.** I did not open the player addresses to referees. A referee would then reach every team of the organizer. Instead, `SquadService` first finds the match with the same check that the other referee actions use, so another referee, the organizer and a team manager do not get through. Only then it asks the player service for the players of the two teams of this match. For this, the player service has one method without a check of who asks, and its comment says that the caller must have checked already. This is the same approach as `findById`, which the events already use.

**3. A match without both teams has no squads.** In a knockout, a later match is empty until the winners are known. The answer is 409 with a clear message, the same as when a referee tries to start such a match.

**4. The team manager gets one address for the matches of their team.** `GET /api/team-manager/matches` lists the matches in which the manager's team plays, in all its tournaments, with the score of each. The team is found from the logged-in user, so the manager can never ask for another team. A manager without a team gets 404, as with `/api/teams/mine`, and a team that is in no tournament gets an empty list.

**5. It lives in the matches module.** The teams module must not depend on matches, because matches already depends on teams, and a dependency in both directions would be a cycle. The new service uses the team service to find the team, and the tournament service to find its entries.

**6. The score is counted as everywhere.** The team matches use the same score counting as the public pages. Nothing new is stored.

## 3. Alternatives I considered

**A. Open the player list to referees.** It needs no new address. I rejected it because a referee would see the players of any team of the organizer, and not only the two teams of the match.

**B. Put the squads inside the match details.** It saves one request. I rejected it because the same details are read by the organizer, who has no need for the players, and the details are asked for every few seconds.

**C. A team manager reads the public pages.** The public pages already show the matches. I rejected it because the manager would have to find the team's matches among all tournaments, and the public pages show tournaments only after the schedule is made.

## 4. Consequences

- The squads are the whole team. A match sheet, with the starters and the substitutes that the team chose, is a planned extension, so for now the referee can choose any player of the two teams.
- A player can appear in the list who was already sent off or substituted. The rules of the events still refuse such an event, and the website hides these players.
- The team matches ask for all the entries of the team and the matches of them. For a local tournament this is a small number of rows, so it needs no paging.
