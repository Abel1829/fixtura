# Decision record 003: authentication with signed tokens

Status: accepted
Date: 29 November 2026

## 1. Context

Fixtura has users who log in (organizers, referees and team managers) and spectators who do not. Security and access control is one of my high characteristics (`docs/architecture/01-architecture-characteristics.md`, section 5.2). Every operation that changes data has to know who is asking and what that person may do, and the server has to check it on every request.

The website is a separate React application that talks to the server application over HTTP. The server should not keep a memory of each logged-in user between two requests, because that would make it harder to run more than one copy of the application later.

## 2. Decision

I use **signed tokens** (JWT, JSON Web Tokens) with Spring Security.

- **Login.** The user sends an email and a password to `POST /api/auth/login`. The server checks the password against the BCrypt hash. If it matches, the server returns a token. A wrong password and an unknown email give exactly the same answer, so the login cannot be used to find out which emails exist.
- **The token.** It contains the user id (the subject), the email, the role, the time it was issued and the time it expires. The server signs it with a secret using HS256. The token lives for 8 hours.
- **Every later request.** The website sends the token in the header `Authorization: Bearer <token>`. Spring Security checks the signature and the expiry before the request reaches my code. The role of the token becomes an authority such as `ROLE_ORGANIZER`.
- **Open addresses.** Only the health check (`/actuator/health`) and the addresses under `/api/auth/` are open. Everything else needs a valid token. The public pages for spectators will be added to this list when they are built.
- **Registration.** Anyone can register as an organizer. Referees and team managers are created by an organizer.
- **The secret.** It is read from the environment variable `JWT_SECRET`. The default in `../../../../../Downloads/files/application.yml` is only for development.

## 3. Alternatives I considered

**A. Server sessions with cookies.** The server remembers each login. It is simple and a logout takes effect at once. I rejected it because the server would keep state, which makes running several copies harder, and cookies need protection against CSRF attacks.

**B. A separate identity server such as Keycloak.** It is how large systems do it, and it offers many features. I rejected it because it is another program to run and learn, and my time is limited. It would also add a container that the architecture documents do not have.

**C. Tokens signed with a key pair (RS256).** The server signs with a private key and anyone can check with a public key. It is needed when several services must verify tokens without holding a secret. I rejected it because only the main application checks tokens. The worker of the distributed version receives messages from the broker and does not handle user requests.

## 4. Consequences

**Good:**
- The server does not keep any login state. Any copy of the application can check a token.
- The check happens in one place, in the security configuration, before my own code runs.
- Roles in the token make the permission checks simple to write and to test.

**Costs and risks:**
- A token is valid until it expires. A logout on the website only throws the token away, and the server cannot cancel it earlier. Eight hours limits the damage. Refresh tokens or a list of cancelled tokens are possible extensions.
- If a user's role changes, the old token keeps the old role until it expires.
- Whoever knows the secret can create tokens, so the secret must not be in the repository for a real server. The default is only for development.
- Open registration lets anyone create an organizer account. This is acceptable for a tournament platform, and a limit on registrations is a possible extension.

## 5. Related documents

- `docs/architecture/01-architecture-characteristics.md`: the security characteristic.
- `docs/architecture/05-code-map.md`: where the code of this decision is.
