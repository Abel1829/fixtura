# API overview

Last updated: 02 January 2026

## 1. What this document is

This is a list of every address of the application: the method, the address, who may use it and what it does. It is made from the controllers in `backend/src/main/java/com/fixtura/backend`, so it lists exactly what exists. How the rules work is in the decision records, and where each controller is in the code is in `05-code-map.md`.

## 2. How to read it

- **Login.** Every address except the ones for "Everyone" needs the header `Authorization: Bearer <token>`. The token comes from `POST /api/auth/login`.
- **Roles.** A wrong role gets **403**. A missing or false token gets **401**.
- **Ownership.** An organizer reaches only their own data, a team manager only their own team, and a referee only the matches assigned to them. Someone else's data gets **404**, not 403, so nobody learns what exists (decision record 005).
- **Errors.** Every error has the form `{"error": "a short message"}`. **400** is a wrong request, **404** is not found, and **409** is a conflict with the state of the data, for example a name that is already used.
- **Times.** Times are ISO 8601 date-times, for example `2027-01-02T10:00:00+01:00`.
- **The public pages** need no login and answer with a short cache of a few seconds (decision record 013).

## 3. Login and account

| Method | Address | Who | What it does |
|---|---|---|---|
| `POST` | `/api/auth/login` | Everyone | Checks the email and password and returns a signed token: `token`, `tokenType` and `expiresInSeconds`. A wrong password and an unknown email give the same answer. |
| `POST` | `/api/auth/register` | Everyone | Creates an organizer account. The body has `email`, `password` (at least 8 characters) and `displayName`. |
| `GET` | `/api/me` | Any logged-in user | The logged-in user: `id`, `email`, `displayName`, `role` and `organizerId`. |
| `GET` | `/api/users` | Organizer | The referees and team managers that this organizer created. |
| `POST` | `/api/users` | Organizer | Creates a referee or a team manager for this organizer. The body has `email`, `password`, `displayName` and `role`. |

## 4. Pitches

| Method | Address | Who | What it does |
|---|---|---|---|
| `GET` | `/api/pitches` | Organizer | The organizer's pitches. |
| `POST` | `/api/pitches` | Organizer | Creates a pitch with `name` and `locationName`. |
| `GET` | `/api/pitches/{id}` | Organizer | One pitch. |
| `PUT` | `/api/pitches/{id}` | Organizer | Changes a pitch. |
| `DELETE` | `/api/pitches/{id}` | Organizer | Deletes a pitch. It is refused with 409 while a tournament uses it. |

## 5. Teams and players

| Method | Address | Who | What it does |
|---|---|---|---|
| `GET` | `/api/teams` | Organizer | The organizer's teams. |
| `POST` | `/api/teams` | Organizer | Creates a team with `name` and an optional `managerId`. |
| `GET` | `/api/teams/mine` | Team manager | The team that the logged-in team manager manages. It answers 404 when there is none. |
| `GET` | `/api/teams/{id}` | Organizer | One team. |
| `PUT` | `/api/teams/{id}` | Organizer | Changes the name and the team manager of a team. A manager can manage only one team. |
| `DELETE` | `/api/teams/{id}` | Organizer | Deletes a team with its players. It is refused with 409 while a tournament uses it. |
| `GET` | `/api/teams/{teamId}/players` | Organizer or Team manager | The players of a team. A team manager can only ask for their own team. |
| `POST` | `/api/teams/{teamId}/players` | Organizer or Team manager | Adds a player with `fullName` and `shirtNumber` (1 to 99, unique in the team). |
| `PUT` | `/api/teams/{teamId}/players/{playerId}` | Organizer or Team manager | Changes a player. |
| `DELETE` | `/api/teams/{teamId}/players/{playerId}` | Organizer or Team manager | Removes a player. It is refused with 409 when the player has match events. |

## 6. Tournaments

| Method | Address | Who | What it does |
|---|---|---|---|
| `GET` | `/api/tournaments` | Organizer | The organizer's tournaments. |
| `POST` | `/api/tournaments` | Organizer | Creates a tournament in the status DRAFT. The body has `name`, `format` (LEAGUE or KNOCKOUT), `firstKickoff`, and optionally `matchMinutes`, `breakMinutes` and `doubleRound`. |
| `GET` | `/api/tournaments/{id}` | Organizer | One tournament. |
| `PUT` | `/api/tournaments/{id}` | Organizer | Changes a tournament. Only while it is a DRAFT. |
| `DELETE` | `/api/tournaments/{id}` | Organizer | Deletes a tournament. Only while it is a DRAFT. |
| `GET` | `/api/tournaments/{id}/entries` | Organizer | The teams entered in the tournament, with their seeds. |
| `POST` | `/api/tournaments/{id}/entries` | Organizer | Enters a team with `teamId` and an optional `seed`. A team can be in one unfinished tournament at a time. |
| `DELETE` | `/api/tournaments/{id}/entries/{entryId}` | Organizer | Takes a team out of the tournament. Only while it is a DRAFT. |
| `GET` | `/api/tournaments/{id}/pitches` | Organizer | The pitches that the tournament uses. |
| `POST` | `/api/tournaments/{id}/pitches` | Organizer | Chooses a pitch for the tournament with `pitchId`. Only while it is a DRAFT. |
| `DELETE` | `/api/tournaments/{id}/pitches/{pitchId}` | Organizer | Takes a pitch out of the tournament. Only while it is a DRAFT. |
| `GET` | `/api/tournaments/{tournamentId}/matches` | Organizer | The matches of the tournament with team and pitch names. |
| `POST` | `/api/tournaments/{tournamentId}/schedule` | Organizer | Makes all the matches of a league, or the whole bracket of a knockout, places them on the chosen pitches, and turns the tournament into RUNNING. It can be done once. |
| `GET` | `/api/tournaments/{tournamentId}/standings` | Organizer | The league table, counted from the finished matches. A knockout has none (400). |

## 7. Matches: organizer and referee

| Method | Address | Who | What it does |
|---|---|---|---|
| `GET` | `/api/matches/{matchId}` | Organizer or Referee | A match with its score and its events. The organizer sees matches of their tournaments, and a referee only their own matches. |
| `POST` | `/api/matches/{matchId}/end` | Referee | Ends the match. The result is final. A level knockout match needs the penalties first. The winner of a knockout match moves to the next match. |
| `POST` | `/api/matches/{matchId}/events` | Referee | Records a goal, own goal, yellow card, red card or substitution, with `type`, `playerId`, `minute`, and for a substitution `otherPlayerId`. |
| `DELETE` | `/api/matches/{matchId}/events/{eventId}` | Referee | Removes a mistaken event. Only while the ball is in play. |
| `POST` | `/api/matches/{matchId}/half-time` | Referee | FIRST_HALF to HALF_TIME. |
| `PUT` | `/api/matches/{matchId}/penalties` | Referee | Records the result of the penalty shoot-out of a level knockout match: `homePenalties` and `awayPenalties`, which must differ. |
| `PUT` | `/api/matches/{matchId}/referee` | Organizer | Assigns a referee with `refereeId`. The referee cannot be in two matches at the same time. |
| `POST` | `/api/matches/{matchId}/second-half` | Referee | HALF_TIME to SECOND_HALF. |
| `GET` | `/api/matches/{matchId}/squads` | Referee | The players of both teams of the match, by shirt number, for the event form. |
| `POST` | `/api/matches/{matchId}/start` | Referee | Starts the match: SCHEDULED to FIRST_HALF. |
| `GET` | `/api/referee/matches` | Referee | The matches assigned to the logged-in referee. |
| `GET` | `/api/team-manager/matches` | Team manager | The matches of the logged-in team manager's team, with the score of each. |

## 8. News

| Method | Address | Who | What it does |
|---|---|---|---|
| `GET` | `/api/news` | Organizer | The organizer's news posts. |
| `POST` | `/api/news` | Organizer | Publishes a post with `title`, `body` and an optional `tournamentId`. It is public at once. |
| `GET` | `/api/news/{id}` | Organizer | One post of the organizer. |
| `PUT` | `/api/news/{id}` | Organizer | Changes a post. |
| `DELETE` | `/api/news/{id}` | Organizer | Deletes a post. |

## 9. Public pages for spectators

| Method | Address | Who | What it does |
|---|---|---|---|
| `GET` | `/api/public/live` | Everyone | The matches that are being played now. |
| `GET` | `/api/public/matches` | Everyone | The matches that start in a period, in all tournaments. Query: `from` and `to` as ISO date-times. The period is at most 62 days. |
| `GET` | `/api/public/matches/{matchId}` | Everyone | The live view of a match with its events. |
| `GET` | `/api/public/news` | Everyone | The latest 50 posts, newest first. Query: optional `tournamentId`. |
| `GET` | `/api/public/news/{postId}` | Everyone | One post. |
| `GET` | `/api/public/tournaments` | Everyone | All tournaments that are not drafts. |
| `GET` | `/api/public/tournaments/{tournamentId}` | Everyone | One tournament with its teams and pitches. |
| `GET` | `/api/public/tournaments/{tournamentId}/bracket` | Everyone | The knockout bracket, by round, with the names of the rounds. |
| `GET` | `/api/public/tournaments/{tournamentId}/matches` | Everyone | Its matches with the score. |
| `GET` | `/api/public/tournaments/{tournamentId}/standings` | Everyone | The league table. |

## 10. Related documents

- `docs/architecture/05-code-map.md`: where each controller is.
- `docs/decisions/003-authentication-with-signed-tokens.md`, `004-role-checks-on-controller-methods.md` and `005-conventions-for-endpoints-that-own-data.md`: login, roles and ownership.
- `docs/decisions/013-the-public-api-for-spectators.md`: what spectators can see.
