# Decision record 014: a test database, demo data and access for the website

Status: accepted
Date: 25 December 2026

## 1. Context

Three practical things had to be decided before a website can use the application.

**The tests and the application shared one database.** The tests clean up after themselves, because each one runs in a transaction that is rolled back. But the public pages show everything that is in the database, and some tests check for example that the list of tournaments is empty, or that exactly one match is being played. As soon as I put an example in the development database, these tests would fail, and a test that fails for the wrong reason is worse than no test.

**A demonstration needs data.** Typing twenty commands before every demonstration is slow and error-prone, and the evaluation needs a result that can be seen at once: a league with a live match, a knockout with a bracket, a table.

**A browser blocks calls to another address.** The website will run on its own address (port 5173 in development) and call the application on port 8081. The browser refuses this unless the application says that this website is allowed.

## 2. Decision

**1. The tests have their own database.** `fixtura_test` lives in the same PostgreSQL server as the application database `fixtura`. The Gradle task that runs the tests sets the address of the database with a system property, so no test needs to change. The migrations create the tables in it on the first run. The database is created by a script in `docker/postgres-init`, which PostgreSQL runs when it creates its data for the first time, and once by hand for a server that already exists.

**2. The demo data is a profile, and it is loaded by a service.** `DemoDataService` creates an example using the same services as the application, so it follows all the rules. A second class, `DemoDataRunner`, calls it, and it exists only when the application starts with the profile `demo`. Without the profile nothing is added. The example is only loaded once: a second start finds the demo organizer and changes nothing.

**3. The example shows every situation that the website has to draw.** An organizer, two referees and a team manager; eight teams with five players each; a league in which two rounds are finished and a match is in the second half; a knockout with two finished semi-finals, one of them decided on penalties, and the final still to come; and a draft that spectators cannot see. The times are counted from the moment of loading, so the live match is really "now".

**4. The application allows exactly one website.** The address is a setting, `fixtura.cors.allowed-origins`, with the development server as its default. The methods are GET, POST, PUT, DELETE and OPTIONS, and the headers are `Authorization` and `Content-Type`. The login goes in a header, not in a cookie, so cookies are not allowed. The browser may remember the permission for an hour. A website at any other address is refused with 403.

## 3. Alternatives I considered

**A. Keep one database and make the tests ignore other data.** It would save a database. I rejected it because every new test would have to remember to ignore the demo data, and the tests would fail on the machine of anyone who had loaded it.

**B. An in-memory database for the tests.** It is fast and needs no setup. I rejected it because my migrations use things that are specific to PostgreSQL, such as the rule that refuses two matches on one pitch at the same time. A test must run against the same kind of database as the real thing.

**C. A SQL file for the demo data.** It would be simple. I rejected it because the data would be written around the rules and could break them without anyone noticing. Using the services, the example is always valid, and the tests of the demo data are also a test of the services.

**D. Allow every website (`*`).** It is the easiest way to make the browser happy. I rejected it because any website could then call the application from the browser of a logged-in user.

## 4. Consequences

**Good:**
- The tests and the application cannot disturb each other, and I can fill the application database with data and still trust the tests.
- A demonstration starts with one command, and the evaluation can also use it.
- The website can be built against the real answers of the application.

**Costs and risks:**
- There is one more database to create. A server that already exists needs one command by hand, because the script only runs on the first start.
- The demo data takes a few seconds to load and uses the application's own rules, so a change of a rule can make the example fail to load. A test checks this.
- The demo passwords are public, so the demo profile must never be switched on for a real server.
- The allowed website is one fixed list, so a second website needs a setting.

## 5. Related documents

- `docs/decisions/003-authentication-with-signed-tokens.md`: the login that goes in a header.
- `docs/decisions/013-the-public-api-for-spectators.md`: the pages that the demo data is made to show.
- `docs/architecture/05-code-map.md`: where the code of this decision is.
