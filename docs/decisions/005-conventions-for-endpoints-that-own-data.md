# Decision record 005: conventions for endpoints that own data

Status: accepted
Date: 7 December 2026

## 1. Context

Pitches are the first thing in Fixtura that belongs to one organizer, and teams, tournaments and matches will follow. Every one of these features needs the same answers to the same questions, and I want to answer them once, so that all the modules behave in the same way and a reader can learn the pattern from the first one.

The questions are:

- What happens when an organizer asks for a pitch that belongs to someone else?
- Where is the role rule written, so that a new endpoint cannot be forgotten?
- How do the services report errors, so that every module answers in the same way?

## 2. Decision

**1. Someone else's data does not exist.** When an organizer asks for, changes or deletes a pitch that belongs to another organizer, the answer is 404 (not found), the same answer as for a pitch that does not exist. It is not 403 (forbidden). Technically, the services look up things by id and owner together (`findByIdAndOwnerId`), so a pitch of another organizer is simply not found.

**2. The role rule sits on the controller class.** `@PreAuthorize("hasRole('ORGANIZER')")` is written above the class. It applies to every method, also to methods that are added later. A method that two roles share gets its own rule on the method.

**3. The owner comes from the token.** The controller reads the id of the logged-in user from the signed token and passes it to the service. The id is never taken from the request body or the address.

**4. One set of error types.** The package `common` holds four exceptions: invalid request (400), unauthorized (401), not found (404) and conflict (409). The exceptions of each module extend one of them, and one handler in the `web` package turns them into answers. A new module does not need a change in `web`.

**5. The database is the last safety net.** The code checks first, for example the pitch name, and gives a clear message. If two requests arrive at the same time and the database refuses the second one, the handler answers 409 and not a server error.

## 3. Alternatives I considered

**A. 403 for someone else's data.** It is honest, but it tells a person that the pitch exists. With numbered ids, a person could try all the numbers and learn how many pitches exist and which ids are in use. With 404, nothing is revealed.

**B. One handler method per module exception.** It is explicit, but then `web` has to know every module, and each new module changes it. The four base types keep `web` independent.

**C. A role check inside each service.** I rejected it for the same reason as in decision record 004: the rule would be hidden from the person who reads the endpoint.

## 4. Consequences

**Good:**
- Every feature that follows has the same shape: a controller with a class-level rule, a service that takes the owner id, a repository that looks up by id and owner, and the same error answers.
- The tests for each feature follow the same pattern too: no token gives 401, the wrong role gives 403, the other organizer gets 404, an empty value gives 400, and a duplicate gives 409.

**Costs and risks:**
- An organizer who makes a mistake in an id gets "not found", and cannot tell whether the thing is missing or belongs to someone else. This is acceptable, and the messages stay short and clear.
- The shared exception types create a small dependency of every module on `common`. `common` depends on nothing, so no cycle can appear.
- A module that forgets to look up by owner would leak data. The tests for the other organizer exist for exactly this reason, and every feature must have them.

## 5. Related documents

- `docs/decisions/004-role-checks-on-controller-methods.md`: the role checks at the endpoint.
- `docs/architecture/05-code-map.md`: where the code of this decision is.
