# Decision record 004: role checks on the controller methods

Status: accepted
Date: 6 December 2026

## 1. Context

Fixtura has three kinds of users with an account and one kind without. Each endpoint must be allowed for some of them and refused for the others. An organizer creates referees and team managers, a referee records match events, a team manager looks after the players of one team, and a spectator only reads. A mistake here lets one person change data that belongs to somebody else, so it is the most important part of my security characteristic.

Two different questions have to be answered for every request:

- **Role:** is this kind of user allowed to use this endpoint at all? For example, a referee may not create users.
- **Ownership:** may this user touch this particular thing? For example, an organizer may only see the users they created themselves.

## 2. Decision

I answer the two questions in two different places.

- **The role is checked at the endpoint.** Each controller method carries a rule, such as `@PreAuthorize("hasRole('ORGANIZER')")`, right above the method. Spring Security evaluates it before my code runs. A request without a valid token gets the answer 401 (unauthorized), and a logged-in user with the wrong role gets 403 (forbidden).
- **The ownership is checked in the service and in the query.** The id of the logged-in user is read from the token, and the service uses it to find or change only the things that belong to that user. For example, `listUsersOfOrganizer(organizerId)` only returns the users of that organizer. The id is never taken from the request body, because the client could write any number there.
- **Every new endpoint gets a test for each role that must be refused.** For the user endpoints, a referee and a team manager both get 403, and a request without a token gets 401.
- **Everything is closed by default.** Only the health check and the addresses under `/api/auth/` are open. Every other address needs a valid token, even when I forget a rule.

## 3. Alternatives I considered

**A. All rules in one list in the security configuration.** For example, "`/api/users/**` needs the role ORGANIZER". The rules are in one place, which is easy to review. I rejected it because the rule is far from the endpoint it protects, and a new endpoint with a different address pattern can be forgotten. I also expect endpoints that two roles share, such as the players of a team, and these are clearer with the rule written on the method.

**B. Role checks inside the service methods.** The rules would be in one layer, close to the data. I rejected it because the rules would be mixed with the business logic, and the services would need to know about the web security.

**C. A permission table in the database.** It is the most flexible, because permissions could be changed without a new version of the program. I rejected it because three fixed roles are enough for this system, and the table would add code, tests and screens.

## 4. Consequences

**Good:**
- The rule is next to the endpoint, so a reader sees at once who may use it.
- The ownership rule cannot be bypassed from the outside, because the owner always comes from the signed token and never from the request.
- The tests prove the rules and protect them from future changes.

**Costs and risks:**
- A method without a rule is open to every logged-in user, including a referee. The default of "closed to people without a token" does not help here. The only protection is the discipline of writing the rule and the test for each endpoint, and I check it in every slice.
- The role is read from the token, so a role that changes is only noticed at the next login (see decision record 003).
- Role checks and ownership checks are in two places, and I have to remember both. The code map and the tests list them for each module.

## 5. Related documents

- `docs/decisions/003-authentication-with-signed-tokens.md`: how the token and the role get to the server.
- `docs/architecture/04-domain-model.md`: rule 13 on ownership.
- `docs/architecture/05-code-map.md`: where the code of this decision is.
