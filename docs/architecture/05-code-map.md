# Code map

Author: Abel Zewdie Menkir

Last updated: 29 November 2026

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

## 4. Related documents

- `docs/architecture/03-c4-containers.md`: the containers of both architectures.
- `docs/architecture/04-domain-model.md`: the entities and rules that the code implements.
