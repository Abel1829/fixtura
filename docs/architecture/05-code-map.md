# Code map

Author: the Fixtura developer
Last updated: 9 December 2026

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

The `auth` module uses the `identity` module (the user service and the user response), and `identity` does not use `auth`. The modules `identity` and `pitches` use only the `common` package, `teams` uses `identity` and `common`, and `tournaments` uses `pitches`, `teams` and `common`. The `web` module uses only `common`. There is no cycle, which is one of my modularity targets.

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
| Errors | `tournaments/InvalidTournamentException.java`, `../../backend/src/main/java/com/fixtura/backend/tournaments/TournamentNotFoundException.java`, `TournamentLockedException.java`, `TournamentNameAlreadyUsedException.java`, `PitchAlreadyChosenException.java`, `ChosenPitchNotFoundException.java`, `TeamAlreadyEnteredException.java`, `TeamInAnotherTournamentException.java`, `SeedAlreadyUsedException.java`, `EntryNotFoundException.java` | 400, 404 and 409. |
| Messages for deletes | `pitches/PitchInUseException.java`, `teams/TeamInUseException.java`, and the changed `delete` methods of `PitchService` and `TeamService` | A pitch or a team that a tournament uses cannot be deleted, and the answer says why. |
| Tests | `test/.../tournaments/TournamentServiceTest.java`, `TournamentApiTest.java` | The rules of the service, and the whole API: 401 without a token, 403 for a referee and a team manager, 404 for another organizer, and 409 for a started tournament. |

Related documents: the entities `TOURNAMENT`, `TOURNAMENT_PITCH` and `ENTRY` in `04-domain-model.md`, and `docs/decisions/007-tournament-setup-is-a-draft.md`.

## 4. Related documents

- `docs/architecture/03-c4-containers.md`: the containers of both architectures.
- `docs/architecture/04-domain-model.md`: the entities and rules that the code implements.
- `docs/decisions/003-authentication-with-signed-tokens.md`: why tokens are used for login.
- `docs/decisions/004-role-checks-on-controller-methods.md`: where the role and ownership rules are checked.
- `docs/decisions/005-conventions-for-endpoints-that-own-data.md`: the conventions that every module follows.
- `docs/decisions/006-two-roles-on-one-endpoint.md`: how two roles share one endpoint.
- `docs/decisions/007-tournament-setup-is-a-draft.md`: why a tournament is set up as a draft.
