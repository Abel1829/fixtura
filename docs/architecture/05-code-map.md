# Code map

Author: Abel Zewdie
Last updated: 25 December 2026

## 1. Purpose of this document

This document connects the architecture to the code. For each module of the application it lists the folder, the main classes, the database migration and the tests, so that every statement in the architecture documents can be found in the repository. I update it in the same commit as the code it describes.

## 2. Layout of the application

The application is one Spring Boot program in `backend/`. Its code is divided into modules, and each module is one package under `backend/src/main/java/com/fixtura/backend/`. A module keeps its own entities, repositories and later its services and endpoints. Database changes are written as numbered migration files in `backend/src/main/resources/db/migration/`, and Flyway applies them in order when the application starts.

## 3. Modules built so far

### 3.1 Identity

Purpose: the people who log in, and their roles.

| Part | Location | What it does |
|---|---|---|
| Migration | `db/migration/V1__create_app_user.sql` | Creates the `app_user` table. The database itself checks that the role is one of ORGANIZER, REFEREE or TEAM_MANAGER, that the email is unique, and that every user except an organizer belongs to an organizer. |
| Entity | `identity/AppUser.java` | One row of `app_user` as a Java object. |
| Role | `identity/Role.java` | The three roles that have an account. A spectator has no account. |
| Repository | `identity/AppUserRepository.java` | Finds users by email and saves them. |
| Tests | `test/.../identity/AppUserRepositoryTest.java` | Checks saving, finding by email, and the three rules that the database enforces. |
| Password encoder | `identity/PasswordConfig.java` | Provides the BCrypt encoder. BCrypt is slow on purpose and adds a random salt to each hash. |
| Service | `identity/UserService.java` | The rules for creating users: `registerOrganizer` and `createUserForOrganizer`. It lowercases and trims the email, refuses duplicates, checks the name and the password length, stores only the hash, and lets an organizer create only referees and team managers. |
| Exceptions | `identity/EmailAlreadyUsedException.java`, `identity/InvalidUserException.java` | The two errors the service throws. They become HTTP answers when the endpoints are added. |
| Service tests | `test/.../identity/UserServiceTest.java` | One test for each rule of the service. |

Related documents: the entity `APP_USER` and rules 13 and 14 in `04-domain-model.md`.

### 3.2 Authentication

Purpose: logging in, and checking who sends each request. The reasons for the choices are in decision record 003.

| Part | Location | What it does |
|---|---|---|
| Security rules | `auth/SecurityConfig.java` | Keeps `/actuator/health` and `/api/auth/**` open and requires a valid token everywhere else. No sessions and no cookies. The role in the token becomes an authority such as `ROLE_ORGANIZER`, and `@EnableMethodSecurity` switches on the rules written on the controller methods. |
| Signing | `auth/JwtConfig.java` | The encoder that signs tokens and the decoder that checks them, both with the same secret (HS256). |
| Tokens | `auth/TokenService.java`, `auth/IssuedToken.java` | Creates a token with the user id, email, role and expiry time. |
| Endpoints | `auth/AuthController.java` | `POST /api/auth/register` creates an organizer. `POST /api/auth/login` returns a token. |
| Who am I | `auth/MeController.java` | `GET /api/me` shows the logged-in user. It is the first protected address. |
| Messages | `auth/RegisterRequest.java`, `auth/LoginRequest.java`, `auth/TokenResponse.java` | What goes in and out of the register and login endpoints. |
| Login check | `identity/UserService.java` (`authenticate`), `identity/InvalidCredentialsException.java` | Checks the password. A wrong password and an unknown email give the same error. |
| Error answers | `web/ApiExceptionHandler.java`, `web/ErrorResponse.java` | Turns the errors of the services into HTTP answers: 400, 401 and 409. |
| Settings | `resources/application.yml` (`fixtura.security`) | The secret (from `JWT_SECRET`, with a development default) and the token lifetime of 8 hours. |
| Tests | `test/.../auth/AuthApiTest.java`, `test/.../identity/UserServiceTest.java` | Registration, login, wrong passwords, a token with the right claims, and requests with no token, a false token and a valid token. |

Related documents: `docs/decisions/003-authentication-with-signed-tokens.md`.

### 3.3 Roles and ownership

Purpose: an organizer creates the referees and team managers, and everybody else is refused. The reasons for the choices are in decision record 004.

| Part | Location | What it does |
|---|---|---|
| Endpoints | `identity/UserController.java` | `POST /api/users` creates a referee or a team manager for the logged-in organizer. `GET /api/users` lists the users of that organizer. Both carry `@PreAuthorize("hasRole('ORGANIZER')")`. |
| Messages | `identity/CreateUserRequest.java`, `identity/UserResponse.java` | What goes in and out. `UserResponse` never contains the password hash, and it shows the organizer id. |
| Ownership | `identity/UserService.java` (`createUserForOrganizer`, `listUsersOfOrganizer`), `identity/AppUserRepository.java` | The organizer id comes from the token, never from the request. The query only returns the users of that organizer. |
| Tests | `test/.../identity/UserApiTest.java` | A referee and a team manager get 403, a request without a token gets 401, an organizer cannot create another organizer, and an organizer only sees their own users. |

Related documents: `docs/decisions/004-role-checks-on-controller-methods.md`.

### 3.4 Dependency direction

The `auth` module uses the `identity` module (the user service and the user response), and `identity` does not use `auth`. The modules `identity` and `pitches` use only the `common` package, `teams` uses `identity` and `common`, `tournaments` uses `pitches`, `teams` and `common`, `matches` uses `tournaments`, `teams`, `identity` and `common`, `publicapi` uses `matches`, `tournaments` and `common`, and `demo` uses the services of all the other modules. The `web` module uses only `common`. There is no cycle, which is one of my modularity targets.

### 3.5 Pitches

Purpose: the playing fields of an organizer. Teams have no home ground, so a tournament later chooses among these pitches.

| Part | Location | What it does |
|---|---|---|
| Migration | `db/migration/V2__create_pitch.sql` | Creates the `pitch` table. The database refuses two pitches with the same name for one organizer, whatever the capitals. |
| Entity | `pitches/Pitch.java` | One row of `pitch`. It stores the owner as an id, so this module does not depend on `identity`. |
| Repository | `pitches/PitchRepository.java` | Finds pitches by owner, and by id together with the owner. |
| Service | `pitches/PitchService.java` | `create`, `list`, `get`, `update` and `delete`. Every method takes the owner id and only works on that owner's pitches. It trims and checks the name and the location. |
| Endpoints | `pitches/PitchController.java` | `POST`, `GET`, `PUT` and `DELETE` on `/api/pitches`. The rule `hasRole('ORGANIZER')` is on the class. |
| Messages | `pitches/PitchRequest.java`, `pitches/PitchResponse.java` | What goes in and out. |
| Errors | `pitches/InvalidPitchException.java`, `pitches/PitchNameAlreadyUsedException.java`, `pitches/PitchNotFoundException.java` | 400, 409 and 404. |
| Tests | `test/.../pitches/PitchServiceTest.java`, `test/.../pitches/PitchApiTest.java` | The rules of the service, and the whole API: no token gives 401, a referee and a team manager get 403, and another organizer gets 404. |
| Test helper | `test/.../support/Accounts.java` | Creates an organizer, a referee or a team manager through the real endpoints and logs them in. |

Related documents: the entity `PITCH` and rule 13 in `04-domain-model.md`, and `docs/decisions/005-conventions-for-endpoints-that-own-data.md`.

### 3.6 Shared error types

| Part | Location | What it does |
|---|---|---|
| Error types | `common/InvalidRequestException.java`, `common/UnauthorizedException.java`, `common/NotFoundException.java`, `common/ConflictException.java` | The four kinds of error. Each module extends one of them. |
| Handler | `web/ApiExceptionHandler.java` | Turns the four types into 400, 401, 404 and 409, and the database's refusals into 409. |

### 3.7 Teams and players

Purpose: the teams of an organizer and their players. This is the first module that two roles share: the organizer of a team, and the team manager of that team.

| Part | Location | What it does |
|---|---|---|
| Migration | `db/migration/V3__create_team_and_player.sql` | Creates the `team` and `player` tables. The database refuses a duplicate team name for one organizer, a team manager with two teams, a shirt number used twice in a team, and a shirt number outside 1 to 99. Deleting a team deletes its players. |
| Entities | `teams/Team.java`, `teams/Player.java` | One row of each table. They store other things as ids, so the module does not hold objects of other modules. |
| Repositories | `teams/TeamRepository.java`, `teams/PlayerRepository.java` | Find teams by owner, by manager, and by id together with one of them. |
| Team service | `teams/TeamService.java` | The rules for teams. `getForUser` is the one place that decides who reaches a team: the organizer who owns it, or its team manager. It also checks that a manager belongs to the same organizer and manages no other team. |
| Player service | `teams/PlayerService.java` | The rules for players. Every method first goes through `getForUser`. It checks the name, the shirt number and its uniqueness in the team. |
| Endpoints | `teams/TeamController.java`, `teams/PlayerController.java` | `/api/teams` for organizers, `/api/teams/mine` for a team manager, and `/api/teams/{teamId}/players` for both. |
| Messages | `teams/TeamRequest.java`, `teams/TeamResponse.java`, `teams/PlayerRequest.java`, `teams/PlayerResponse.java` | What goes in and out. |
| Errors | `teams/InvalidTeamException.java`, `teams/TeamNameAlreadyUsedException.java`, `teams/TeamManagerAlreadyAssignedException.java`, `teams/TeamNotFoundException.java`, `teams/InvalidPlayerException.java`, `teams/ShirtNumberAlreadyUsedException.java`, `teams/PlayerNotFoundException.java` | 400, 409 and 404. |
| Logged-in user | `identity/CurrentUser.java`, `identity/UserService.java` (`findById`) | Reads the user id and the role from the token. `findById` lets the teams module check a manager without touching the user table. |
| Tests | `test/.../teams/TeamServiceTest.java`, `PlayerServiceTest.java`, `TeamApiTest.java`, `PlayerApiTest.java` | The rules of both services, and the whole API for each role: 401 without a token, 403 for a referee, 404 for another organizer and for a manager of another team. |

Related documents: the entities `TEAM` and `PLAYER` and rules 5, 6 and 13 in `04-domain-model.md`, and `docs/decisions/006-two-roles-on-one-endpoint.md`.

### 3.8 Tournaments

Purpose: setting up a tournament: its details, the pitches that it uses and the teams that take part. It starts as a draft, and the next slice makes its schedule.

| Part | Location | What it does |
|---|---|---|
| Migration | `db/migration/V4__create_tournament.sql` | Creates the tables `tournament`, `tournament_pitch` and `entry`. The database checks the format, the status, the length of a match and of a break, that only a league can have a double round, that a pitch or a team appears once in a tournament, and that a seed is unique and at least 1. |
| Entities | `tournaments/Tournament.java`, `tournaments/TournamentPitch.java`, `tournaments/Entry.java` | One row of each table. `TournamentFormat` and `TournamentStatus` are the two lists of values. |
| Repositories | `tournaments/TournamentRepository.java`, `tournaments/TournamentPitchRepository.java`, `tournaments/EntryRepository.java` | `EntryRepository` also finds the highest seed and tells whether a team is in another unfinished tournament. |
| Service | `tournaments/TournamentService.java` | All the rules. A tournament can only be changed while it is a draft. Pitches and teams must belong to the same organizer. A team plays in one unfinished tournament at a time. Seeds are unique. |
| Endpoints | `tournaments/TournamentController.java` | `/api/tournaments`, `/api/tournaments/{id}/pitches` and `/api/tournaments/{id}/entries`. The rule `hasRole('ORGANIZER')` is on the class. |
| Messages | `tournaments/TournamentRequest.java`, `TournamentResponse.java`, `PitchChoiceRequest.java`, `ChosenPitch.java`, `EntryRequest.java`, `EnteredTeam.java` | What goes in and out. |
| Errors | `tournaments/InvalidTournamentException.java`, `TournamentNotFoundException.java`, `TournamentLockedException.java`, `TournamentNameAlreadyUsedException.java`, `PitchAlreadyChosenException.java`, `ChosenPitchNotFoundException.java`, `TeamAlreadyEnteredException.java`, `TeamInAnotherTournamentException.java`, `SeedAlreadyUsedException.java`, `EntryNotFoundException.java` | 400, 404 and 409. |
| Messages for deletes | `pitches/PitchInUseException.java`, `teams/TeamInUseException.java`, and the changed `delete` methods of `PitchService` and `TeamService` | A pitch or a team that a tournament uses cannot be deleted, and the answer says why. |
| Tests | `test/.../tournaments/TournamentServiceTest.java`, `TournamentApiTest.java` | The rules of the service, and the whole API: 401 without a token, 403 for a referee and a team manager, 404 for another organizer, and 409 for a started tournament. |

Related documents: the entities `TOURNAMENT`, `TOURNAMENT_PITCH` and `ENTRY` in `04-domain-model.md`, and `docs/decisions/007-tournament-setup-is-a-draft.md`.

### 3.9 Matches and the league schedule

Purpose: the matches of a tournament. This slice makes the schedule of a league: who plays whom, when and where. Live events and results come next.

| Part | Location | What it does |
|---|---|---|
| Migration | `db/migration/V5__create_match.sql` | Creates the `match` table. The database checks the status and that a match ends after it starts. An exclusion constraint refuses two matches that overlap on the same pitch, and a match may start when the other ends. |
| Entity | `matches/Match.java`, `matches/MatchStatus.java` | One row of `match`, with the five statuses of a match. The teams are entries, and the referee is empty until one is assigned. |
| Repository | `matches/MatchRepository.java` | Finds the matches of a tournament, and tells whether a pitch is used in a period. |
| Pairs | `matches/LeagueScheduler.java` | The circle method. It only works with numbers: for a number of teams it gives the rounds and the pairs, with the home team first. |
| Time and pitches | `matches/SlotPlanner.java` | Puts the pairs of the rounds into slots and onto pitches. It only works with numbers and times. |
| Service | `matches/ScheduleService.java` | Makes the schedule in one transaction: checks the tournament, plans, checks that the pitches are free, saves the matches, and starts the tournament. It also lists the matches with the names of teams and pitches. |
| Endpoints | `matches/MatchController.java` | `POST /api/tournaments/{id}/schedule` and `GET /api/tournaments/{id}/matches`. The rule `hasRole('ORGANIZER')` is on the class. |
| View | `matches/MatchView.java` | A match with the names of the teams and the pitch. |
| Error | `matches/ScheduleConflictException.java` | 409 when another tournament uses a chosen pitch at these times. |
| Changed | `tournaments/TournamentService.java` (`getDraft`, `start`) | Lets the schedule read a draft and start it. |
| Tests | `test/.../matches/LeagueSchedulerTest.java`, `SlotPlannerTest.java`, `MatchRepositoryTest.java`, `ScheduleServiceTest.java`, `ScheduleApiTest.java` | The pairs and the placement for many sizes, what the database refuses, the schedule for 4, 5 and 64 teams (under ten seconds), and the API with 401, 403 and 404. |

Related documents: the entity `MATCH` and rule 1 in `04-domain-model.md`, and `docs/decisions/008-league-schedule-with-the-circle-method.md`.

### 3.10 Live matches

Purpose: the referee plays a match: the status moves, events are recorded, and the score is counted. The organizer assigns the referee and can look at the match.

| Part | Location | What it does |
|---|---|---|
| Migration | `db/migration/V6__create_match_event.sql` | Adds the finish time to `match` and creates `match_event`. The database checks the type of the event, the minute (0 to 130), the added minutes (0 to 30), and that only a substitution has a second player, who is a different one. |
| Statuses | `matches/MatchStatus.java` | The five statuses in order. `next()` gives the next one and `isInPlay()` tells whether events may be recorded. |
| Events | `matches/MatchEvent.java`, `matches/EventType.java`, `matches/MatchEventRepository.java` | One row of `match_event` and the five types. The team of the player is stored with the event. |
| Score | `matches/ScoreCalculator.java` | Counts the score from the goals. It has no dependencies and is never stored. |
| Match rules | `matches/MatchService.java` | Who reaches a match (the organizer of the tournament, the referee of the match). Assigning a referee: he must belong to the organizer and have no other match at that time. Moving the status one step at a time, and finishing the tournament after its last match. |
| Event rules | `matches/MatchEventService.java` | Records and removes events with all the checks, and gives the match with its score and events (`details`). |
| Names | `matches/MatchViewBuilder.java` | Gives matches the names of the teams and pitches. It is also used by the schedule. |
| Endpoints | `matches/LiveMatchController.java` | `PUT /api/matches/{id}/referee` (organizer), `GET /api/referee/matches` (referee), `GET /api/matches/{id}` (organizer and referee), `POST /api/matches/{id}/start`, `half-time`, `second-half`, `end` and `events`, and `DELETE /api/matches/{id}/events/{eventId}` (referee). The rule `hasRole('REFEREE')` is on the class. |
| Messages | `matches/RefereeRequest.java`, `EventRequest.java`, `EventView.java`, `MatchDetails.java`, `MatchView.java` | What goes in and out. |
| Errors | `matches/InvalidMatchException.java`, `MatchNotFoundException.java`, `InvalidMatchStateException.java`, `MatchNotInPlayException.java`, `RefereeBusyException.java`, `InvalidEventException.java`, `EventNotFoundException.java`, and `teams/PlayerInUseException.java` | 400, 404 and 409. |
| Changed | `tournaments/TournamentService.java` (`getById`, `pitchesOfTournament`, `entriesOfTournament`, `finish`), `teams/PlayerService.java` (`findById`, a clear message when a player has events), `matches/Match.java`, `matches/MatchRepository.java`, `matches/ScheduleService.java` | What the live match needs from the other modules. |
| Tests | `test/.../matches/MatchStatusTest.java`, `ScoreCalculatorTest.java`, `LiveMatchServiceTest.java`, `LiveMatchApiTest.java` | The order of the statuses, the counting of the score, every rule of the events, and the API for every role: 401, 403 and 404. |

Related documents: the entities `MATCH` and `MATCH_EVENT` and rules 1, 7, 8, 9 and 12 in `04-domain-model.md`, and `docs/decisions/009-live-matches.md`.

### 3.11 Standings

Purpose: the league table, counted from the finished matches. Nothing is stored.

| Part | Location | What it does |
|---|---|---|
| Counting | `matches/StandingsCalculator.java` | Counts played, won, drawn, lost, goals for and against, goal difference and points, and ranks the teams: points, then goal difference, then goals scored, then name. It has no dependencies. |
| Service | `matches/StandingsService.java` | Reads the finished matches of a league and their events, counts the score of each match with `ScoreCalculator`, and gives the results to the counting. A knockout has no table. |
| Endpoint | `matches/MatchController.java` | `GET /api/tournaments/{id}/standings` for the organizer of the tournament. |
| Changed | `matches/MatchRepository.java`, `matches/MatchEventRepository.java` | Finished matches of a tournament, and the events of many matches in one query. |
| Tests | `test/.../matches/StandingsCalculatorTest.java`, `StandingsServiceTest.java`, `StandingsApiTest.java` | The ranking rules with small examples, a league of three teams played to the end, an own goal, unfinished matches, and the API for every role. |

Related documents: the entity `STANDING_ROW` and rule 10 in `04-domain-model.md`, and `docs/decisions/010-the-league-table-is-counted-on-every-read.md`.

### 3.12 The knockout bracket

Purpose: the schedule of a knockout. The whole bracket is made at once, with the teams that are already known. The winners moving forward and the penalties come in the next step.

| Part | Location | What it does |
|---|---|---|
| Migration | `db/migration/V7__add_next_match.sql` | Adds the next match and the place in it (`HOME` or `AWAY`) to `match`. The database checks that both are given together, or neither (the final). |
| Bracket | `matches/KnockoutBracket.java` | Works out the matches of the bracket for a number of teams: the pairs of the first round with the seeds 1 v 8, 4 v 5 and so on, the byes for the best seeds, and where the winner of each match goes. It has no dependencies. |
| Timetable | `matches/SlotPlanner.java` (`slots`) | Gives each match of each round a slot, a pitch and a time. The league uses the same method. |
| Entity | `matches/Match.java`, `matches/MatchSide.java` | The link to the next match, and the side (home or away). |
| Service | `matches/ScheduleService.java` | Makes the schedule of a league or of a knockout in one transaction. The knockout is saved from the final backwards, so each match knows the id of the next one. |
| Views | `matches/MatchView.java`, `matches/MatchViewBuilder.java` | A match shows its next match, and a team can be empty until the winner is known. |
| Rules | `matches/MatchService.java`, `matches/MatchEventService.java` | A match that does not have both teams cannot be started. It is shown with a score of 0 to 0 and no events. |
| Tests | `test/.../matches/KnockoutBracketTest.java`, `SlotPlannerTest.java`, `ScheduleServiceTest.java`, `ScheduleApiTest.java`, `LiveMatchServiceTest.java` | The bracket for all sizes from 2 to 64 teams, the byes, the links between the matches, the times of the rounds, and the API. |

Related documents: section 4.2 and the entity `MATCH` in `04-domain-model.md`, and `docs/decisions/011-the-knockout-bracket.md`.

### 3.13 Penalties, the winner and the champion

Purpose: a knockout is played to the end. A level match goes to penalties, the winner moves to the next match, and the final finishes the tournament.

| Part | Location | What it does |
|---|---|---|
| Migration | `db/migration/V8__add_penalties.sql` | Adds the penalties to `match`. The database checks that both numbers are given or none, that they are between 0 and 30, and that they are different. |
| Winner | `matches/KnockoutWinner.java` | Decides the winner from the goals and the penalties. It has no dependencies. |
| Entity | `matches/Match.java` | The penalties, and the placing of a team into one of its two places. |
| Service | `matches/MatchService.java` | `recordPenalties` (knockout only, second half, level match, two different numbers). When a knockout match ends, a level match must have penalties, old penalties are cleared when the score is not level, and the winner is placed into the next match. The last finished match finishes the tournament. `scoreOf` counts the score of a match. |
| Endpoint | `matches/LiveMatchController.java`, `matches/PenaltiesRequest.java` | `PUT /api/matches/{id}/penalties` for the referee of the match. |
| View | `matches/MatchView.java` | A match shows its penalties. |
| Tests | `test/.../matches/KnockoutWinnerTest.java`, `KnockoutPlayServiceTest.java`, `PenaltiesApiTest.java` | Who wins, the winner moving to the right place, penalties for the home and the away team, every invalid case, old penalties being forgotten, knockouts of 2, 3, 4, 5, 6, 8 and 13 teams played to the end, and the API for every role. |

Related documents: rules 11 and 12 in `04-domain-model.md`, and `docs/decisions/012-penalties-and-the-winner-of-a-knockout-match.md`.

### 3.14 The public API for spectators

Purpose: everything that spectators can see, without a login. It is the only part that is open to everybody.

| Part | Location | What it does |
|---|---|---|
| Security | `auth/SecurityConfig.java` | Opens `GET /api/public/**` and nothing else. |
| Endpoints | `publicapi/PublicController.java` | The seven addresses: the tournaments, one tournament, its matches, its table, its bracket, one match, and the matches that are being played now. Every answer may be kept for three seconds (`Cache-Control: max-age=3, public`). |
| Rules | `publicapi/PublicService.java` | A tournament is public when it is not a draft. A draft is "not found". A bracket exists only for a knockout, and a table only for a league. |
| Answers | `publicapi/PublicTournament.java`, `PublicTournamentDetails.java`, `PublicTeam.java`, `PublicPitch.java`, `PublicMatch.java`, `PublicMatchDetails.java`, `PublicRound.java`, `PublicBracket.java` | The public shape of the data. It has no organizer, referee, email or owner. |
| Matches | `publicapi/PublicMatchBuilder.java` | Turns matches into public matches, with the names and the score, looking up the names of a tournament only once. |
| Names of rounds | `publicapi/RoundNames.java` | Round of 16, Quarter-finals, Semi-finals and Final. It has no dependencies. |
| Scores | `matches/MatchScoreService.java` | Counts the score of many matches in one go. The league table uses it as well. |
| Reading | `matches/MatchQueryService.java`, `matches/MatchEventService.java` (`eventsOf`), `tournaments/TournamentService.java` (`listPublic`) | The matches, the events and the tournaments that the public pages need. |
| Changed | `matches/StandingsService.java`, `matches/MatchRepository.java`, `tournaments/TournamentRepository.java` | The table now uses the shared score counting. |
| Tests | `test/.../publicapi/RoundNamesTest.java`, `PublicApiTest.java` | A draft is hidden everywhere, nothing private is shown, the scores, the table, the bracket with round names, the live view and the live list, the cache header, and that only the reading addresses are open. |

Related documents: rule 13 in `04-domain-model.md`, and `docs/decisions/013-the-public-api-for-spectators.md`.

### 3.15 Test database, demo data and access for the website

Purpose: the practical things around the application. The reasons are in decision record 014.

| Part | Location | What it does |
|---|---|---|
| Test database | `docker/postgres-init/create-test-database.sql`, `docker-compose.yml`, `backend/build.gradle` (the `test` task) | A second database, `fixtura_test`, for the automatic tests. The `test` task points the application at it. The application keeps using `fixtura`. |
| Access for the website | `auth/CorsConfig.java`, `auth/SecurityConfig.java` (`cors`), `resources/application.yml` (`fixtura.cors`) | Lets the website of Fixtura, and no other, call the API from a browser. The browser asks first (a preflight request), and this request needs no token. |
| Demo data | `demo/DemoDataService.java` | Creates an organizer, two referees, a team manager, eight teams with players, a league with a live match, a knockout with the final to come, and a draft. It uses the services of the application. It loads only once. |
| Demo start | `demo/DemoDataRunner.java` | Calls the service when the application starts with the profile `demo`. |
| Changed | `identity/UserService.java` (`isEmailUsed`) | Lets the demo data see whether it was loaded already. |
| Tests | `test/.../auth/CorsApiTest.java`, `test/.../demo/DemoDataServiceTest.java` | The permission for the website and the refusal of others, and the demo data: the tournaments, the draft that is hidden, the live match, the table, the bracket, and loading only once. |

Related documents: `docs/decisions/014-test-database-demo-data-and-website-access.md`.

### 3.16 Squads for the referee and the matches of a team manager

Purpose: two things that the website needs. The referee chooses the players of the two teams when recording an event, and a team manager follows the matches and results of their own team. The reasons for the choices are in decision record 015.

| Part | Location | What it does |
|---|---|---|
| Squads | `matches/SquadService.java`, `matches/MatchSquads.java` | Gives the referee of a match the players of both teams, ordered by shirt number, with the team ids and names. A match whose teams are not known yet is refused with 409. |
| Endpoint | `matches/LiveMatchController.java` (`squads`) | `GET /api/matches/{id}/squads`. It sits under the rule `hasRole('REFEREE')` of the class, and the service only finds the match for its own referee. |
| Players of a team | `teams/PlayerService.java` (`playersOfTeam`) | Lists the players of a team without a check of who asks, for the matches module. The check of who may ask is in `SquadService`. |
| Team matches | `matches/TeamMatchService.java`, `matches/TeamMatch.java`, `matches/TeamMatchController.java` | `GET /api/team-manager/matches` gives the matches of the manager's team in all its tournaments, with the score of each. The team comes from the token. A manager without a team gets 404, and a team that plays nowhere gets an empty list. |
| Supporting changes | `tournaments/EntryRepository.java` (`findByTeamId`), `tournaments/TournamentService.java` (`entryIdsOfTeam`), `matches/MatchRepository.java` (`findByHomeEntryIdInOrAwayEntryIdInOrderByStartsAtAscIdAsc`) | Find the entries of a team and the matches in which one of them plays. |
| Tests | `test/.../matches/SquadApiTest.java`, `TeamMatchApiTest.java` | The squads by shirt number, 401, 403 and 404 for everybody who is not the referee of the match, 409 for unknown teams, the matches and the score of a manager's team, and 401, 403 and 404 for the team matches. |

Related documents: the rules for the referee and the team manager in `04-domain-model.md`, and `docs/decisions/015-squads-for-the-referee-and-matches-for-the-team-manager.md`.

### 3.17 News and the matches of a day

Purpose: the public pages need two things that they did not have. Organizers write news that spectators read, and the scores page shows the matches of one day in all tournaments. The reasons for the choices are in decision record 016.

| Part | Location | What it does |
|---|---|---|
| Table | `db/migration/V9__create_news_post.sql` | `news_post` with the owner, an optional tournament, a title and a text. Both text fields must not be empty. If the tournament is deleted, the post stays. |
| Entity and repository | `news/NewsPost.java`, `news/NewsPostRepository.java` | One post. The owner and the tournament are ids, so the module holds no objects of other modules. The repository also gives the latest 50 posts, of everybody or of one tournament. |
| Service | `news/NewsService.java` | The rules: the title has 1 to 150 characters and the text 1 to 5,000. A post can only be about a tournament of the same organizer (400 otherwise). An organizer finds only their own posts (404 for others). |
| Organizer endpoints | `news/NewsController.java`, `NewsRequest`, `NewsResponse` | `POST`, `GET`, `PUT` and `DELETE` on `/api/news`. The rule `hasRole('ORGANIZER')` is on the class, and the owner comes from the token. |
| Public news | `publicapi/PublicService.java` (`news`, `newsPost`), `publicapi/PublicNews.java`, `publicapi/PublicController.java` | `GET /api/public/news`, with an optional `tournamentId`, and `GET /api/public/news/{id}`. The organizer is not shown. The tournament is named only when it is not a draft. |
| Matches of a day | `matches/MatchQueryService.java` (`between`), `matches/MatchRepository.java`, `publicapi/PublicService.java` (`matchesBetween`), `publicapi/InvalidPeriodException.java` | `GET /api/public/matches?from=&to=` gives the matches that start in the period, in all tournaments. The period must be forward and at most 62 days (400 otherwise). |
| Tests | `test/.../news/NewsApiTest.java`, `test/.../publicapi/PublicNewsApiTest.java` | Write, change and delete; the validation; 401, 403 and 404; the public list, the filter and the draft tournament; the matches of one day. |

Related documents: `docs/decisions/016-news-and-the-matches-of-a-day.md`.

## 4. Related documents

- `docs/architecture/03-c4-containers.md`: the containers of both architectures.
- `docs/architecture/04-domain-model.md`: the entities and rules that the code implements.
- `docs/decisions/003-authentication-with-signed-tokens.md`: why tokens are used for login.
- `docs/decisions/004-role-checks-on-controller-methods.md`: where the role and ownership rules are checked.
- `docs/decisions/005-conventions-for-endpoints-that-own-data.md`: the conventions that every module follows.
- `docs/decisions/006-two-roles-on-one-endpoint.md`: how two roles share one endpoint.
- `docs/decisions/007-tournament-setup-is-a-draft.md`: why a tournament is set up as a draft.
- `docs/decisions/008-league-schedule-with-the-circle-method.md`: how the league schedule is made.
- `docs/decisions/009-live-matches.md`: how a live match works.
- `docs/decisions/010-the-league-table-is-counted-on-every-read.md`: why the league table is not stored.
- `docs/decisions/011-the-knockout-bracket.md`: how the knockout bracket is made.
- `docs/decisions/012-penalties-and-the-winner-of-a-knockout-match.md`: penalties and the winner of a knockout match.
- `docs/decisions/013-the-public-api-for-spectators.md`: what spectators can see.
- `docs/decisions/014-test-database-demo-data-and-website-access.md`: the test database, the demo data and the access for the website.
- `docs/decisions/015-squads-for-the-referee-and-matches-for-the-team-manager.md`: how the referee gets the players and the team manager gets the matches.
- `docs/decisions/016-news-and-the-matches-of-a-day.md`: how news works and how the scores page asks for one day.
- `docs/architecture/08-api-overview.md`: every address of the application, with its roles.
