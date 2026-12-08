# Decision record 006: two roles on one endpoint

Status: accepted
Date: 8 December 2026

## 1. Context

Teams and players are the first data in Fixtura that two roles use. The organizer who owns a team may manage its players, and so may the team manager of that team. A referee and a spectator may not. A team manager may only reach the team they manage, and never a team of another manager, even one of the same organizer.

Decision records 004 and 005 give me the tools for one role per endpoint. Here the same endpoint has to let in two roles and give each of them a different view of the data.

## 2. Decision

**1. The role rule lets in both roles.** The controller for players carries `@PreAuthorize("hasAnyRole('ORGANIZER', 'TEAM_MANAGER')")` on the class. A referee gets 403.

**2. The service decides which team each person may reach.** `TeamService.getForUser` looks the team up in a different way for each role: for an organizer by team id and owner (`findByIdAndOwnerId`), and for a team manager by team id and manager (`findByIdAndManagerId`). Any other role, and any other person, does not find the team and gets 404. The player service always starts by asking the team service, so a player is only reachable through a team that the user may reach.

**3. A person is told who they are through the token.** The class `CurrentUser` reads the user id and the role from the signed token. Neither value ever comes from the request.

**4. A team manager has their own address.** `GET /api/teams/mine` returns the team of the logged-in team manager. The method has its own rule, `hasRole('TEAM_MANAGER')`, which wins over the rule of the class (organizer). This keeps the organizer's addresses and the team manager's address apart, instead of one address that changes its answer by role.

**5. The database protects the rules that cannot be broken.** A shirt number is unique in a team and lies between 1 and 99. A team manager manages at most one team (a unique index that ignores teams without a manager). A team name is unique for an organizer, whatever the capitals. Deleting a team deletes its players (`on delete cascade`).

**6. The manager must belong to the organizer.** When a team gets a manager, the service checks that the user exists, has the role TEAM_MANAGER, was created by the same organizer, and does not manage another team.

## 3. Alternatives I considered

**A. Separate endpoints for each role.** For example one set of address for the organizer and one for the team manager. Every rule would be simpler to read, but almost every line of the code would be written twice, and a change would have to be made in two places.

**B. One address whose answer depends on the role.** For example `GET /api/teams` that returns all the teams to an organizer and only one team to a team manager. It is compact, but one address with two meanings is harder to test and to explain, so I used a separate address for the team manager.

**C. Checking the access in the controller.** It would be near the endpoint, but the controllers would grow with logic, and the same check would be needed in each controller. The rule belongs in the service next to the data.

## 4. Consequences

**Good:**
- One implementation of each feature serves both roles, and the rule for "who reaches which team" exists in one method.
- A team of somebody else is never revealed: the answer is 404 in every case.
- The tests list each combination of role and team, so a mistake in the access rules would be seen at once.

**Costs and risks:**
- The module `teams` uses the module `identity` to check the team manager. The direction is one way, `teams` to `identity`, so there is no cycle.
- A new service that works on the data of a team must remember to go through `TeamService.getForUser`. A direct look-up of a team by id would skip the check. The tests for "another team gives 404" are written for each such service.
- A team manager keeps their token for up to eight hours (decision record 003). If the organizer takes the manager away from a team, the manager keeps the old token, but the lookup by manager id finds nothing, so they lose access at once. Only the role claim is old, and not the access to the team.

## 5. Related documents

- `docs/decisions/004-role-checks-on-controller-methods.md`
- `docs/decisions/005-conventions-for-endpoints-that-own-data.md`
- `docs/architecture/04-domain-model.md`: the entities TEAM and PLAYER and the rules 5, 6 and 13.
- `docs/architecture/05-code-map.md`: where the code of this decision is.
