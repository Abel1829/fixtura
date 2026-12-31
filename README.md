# Fixtura

Fixtura is a full-stack tournament management system for football, built for a local tournament organizer. Organizers create tournaments in a league or knockout format and generate the match schedule, referees record what happens in each match, team managers look after the players of their team, and spectators follow scores, tables and brackets on a public website without logging in.

I am building Fixtura as two architectures that solve the same problem, so that I can compare them:

1. **A monolith**: one Spring Boot application with one PostgreSQL database and a React website.
2. **A distributed version**: the same system, with the processing that happens after a match is finished moved into a separate worker program. The application and the worker communicate through RabbitMQ and an Apache Camel route.

The reasons for this choice are written down in [decision record 001](docs/decisions/001-monolith-first-then-distributed.md).

## Status

The monolith is under construction. The database and the Spring Boot application start and connect to each other. The features are added one small piece at a time, and the documents in `docs` are updated together with the code.

## Technology

| Part | Technology |
|---|---|
| Server application | Java 21, Spring Boot, Gradle |
| Database | PostgreSQL 16 |
| Website | React (planned) |
| Messaging for the distributed version | RabbitMQ, Apache Camel (planned) |
| Running the system | Docker and Docker Compose |

## Repository layout

```
fixtura/
  backend/           Spring Boot application (the monolith)
  frontend/          React website
  branding/          Logo files and icons
  docs/
    architecture/    Characteristics, C4 diagrams, domain model
    decisions/       Decision records
  docker-compose.yml PostgreSQL database for development
```

More folders are added when those parts are built.

## How to run it

### What you need

- Java 21
- Docker Desktop (it must be running)
- Git

### 1. Get the code

```
git clone https://github.com/Abel1829/fixtura.git
cd fixtura
```

### 2. Start the database

```
docker compose up -d
docker compose ps
```

`fixtura-db` should be running and, after a few seconds, healthy. The database is available on port 5434 of the computer. The development password is `fixtura_dev`, and it is meant for local use only.

### 3. Start the application

```
cd backend
.\gradlew.bat bootRun
```

On macOS or Linux, use `./gradlew bootRun`. The first start downloads the libraries and takes a few minutes. The application listens on port 8081.

### 4. Check that it works

Open this address in a browser:

```
http://localhost:8081/actuator/health
```

The answer contains `"status":"UP"` and a `db` entry that is also `UP`. This means that the application is running and that it can reach the database.

### Run the tests

```
cd backend
.\gradlew.bat test
```

The database must be running, because the tests start the application. The tests use their own database, `fixtura_test`, so they never touch the data of the application. The compose file creates it when the database is created for the first time. For a database that already exists, create it once:

```
docker exec -it fixtura-db psql -U fixtura -d fixtura -c "create database fixtura_test;"
```

### Run the website

The website needs Node.js (the LTS version). With the database and the application running:

```powershell
cd frontend
npm install
npm run dev
```

Open http://localhost:5173. The public pages are at `/watch`, and staff log in at `/login`. The development server forwards every `/api` request to the application on port 8081.

### Load the demo data

To fill the application with an example (a league with a match in the second half, a knockout with the final to come, and a draft), start it with the profile `demo`:

```
cd backend
.\gradlew.bat bootRun --args="--spring.profiles.active=demo"
```

The example is loaded once. You can log in as `demo.organizer@fixtura.demo`, `demo.referee1@fixtura.demo`, `demo.referee2@fixtura.demo` or `demo.manager@fixtura.demo`, all with the password `demo-password`. The profile is only for development.

### Stop everything

Press `Ctrl+C` in the terminal where the application runs, then:

```
docker compose stop
```

## The addresses for spectators

Spectators do not log in. These addresses only read, and a tournament is shown as soon as it is not a draft any more.

| Address | Shows |
|---|---|
| `GET /api/public/tournaments` | The tournaments |
| `GET /api/public/tournaments/{id}` | A tournament with its teams and pitches |
| `GET /api/public/tournaments/{id}/matches` | Its matches, with the score |
| `GET /api/public/tournaments/{id}/standings` | The league table |
| `GET /api/public/tournaments/{id}/bracket` | The knockout bracket, by round |
| `GET /api/public/matches/{id}` | The live view of a match, with its events |
| `GET /api/public/live` | The matches that are being played now |

## Documentation

| Document | Content |
|---|---|
| [Architecture characteristics](docs/architecture/01-architecture-characteristics.md) | The qualities Fixtura must have, ranked, with measurable targets |
| [C4 context](docs/architecture/02-c4-context.md) | Fixtura and its users |
| [C4 containers](docs/architecture/03-c4-containers.md) | The containers of the monolith and of the distributed version |
| [Domain model](docs/architecture/04-domain-model.md) | The entities, their relationships and the rules of the system |
| [Code map](docs/architecture/05-code-map.md) | Where each part of the architecture is in the code |
| [Decision record 001](docs/decisions/001-monolith-first-then-distributed.md) | Why there are two architectures |
| [Decision record 002](docs/decisions/002-scope-local-tournament.md) | Why the scope is a local tournament |
| [Decision record 003](docs/decisions/003-authentication-with-signed-tokens.md) | Why login uses signed tokens |
| [Decision record 004](docs/decisions/004-role-checks-on-controller-methods.md) | Where the role and ownership rules are checked |
| [Decision record 005](docs/decisions/005-conventions-for-endpoints-that-own-data.md) | The conventions for endpoints that own data |
| [Decision record 006](docs/decisions/006-two-roles-on-one-endpoint.md) | How two roles share one endpoint |
| [Decision record 007](docs/decisions/007-tournament-setup-is-a-draft.md) | Why a tournament is set up as a draft |
| [Decision record 008](docs/decisions/008-league-schedule-with-the-circle-method.md) | How the league schedule is made |
| [Decision record 009](docs/decisions/009-live-matches.md) | How a live match works |
| [Decision record 010](docs/decisions/010-the-league-table-is-counted-on-every-read.md) | Why the league table is not stored |
| [Decision record 011](docs/decisions/011-the-knockout-bracket.md) | How the knockout bracket is made |
| [Decision record 012](docs/decisions/012-penalties-and-the-winner-of-a-knockout-match.md) | Penalties and the winner of a knockout match |
| [Decision record 013](docs/decisions/013-the-public-api-for-spectators.md) | What spectators can see |
| [Decision record 014](docs/decisions/014-test-database-demo-data-and-website-access.md) | The test database, the demo data and the access for the website |
| [Decision record 015](docs/decisions/015-squads-for-the-referee-and-matches-for-the-team-manager.md) | How the referee gets the players of a match and a team manager gets the matches of their team |
| [Decision record 016](docs/decisions/016-news-and-the-matches-of-a-day.md) | How organizers publish news and how the scores page asks for the matches of one day |
