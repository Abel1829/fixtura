create table team (
    id         bigserial    primary key,
    owner_id   bigint       not null references app_user (id),
    manager_id bigint       references app_user (id),
    name       varchar(100) not null,
    created_at timestamptz  not null default now()
);

-- an organizer cannot have two teams with the same name, whatever the capitals
create unique index team_owner_name_idx on team (owner_id, lower(name));

-- a team manager manages at most one team
create unique index team_manager_idx on team (manager_id) where manager_id is not null;

create index team_owner_id_idx on team (owner_id);

create table player (
    id           bigserial    primary key,
    team_id      bigint       not null references team (id) on delete cascade,
    full_name    varchar(100) not null,
    shirt_number integer      not null,
    created_at   timestamptz  not null default now(),

    constraint player_shirt_number_range check (shirt_number between 1 and 99),
    constraint player_team_shirt_unique unique (team_id, shirt_number)
);

create index player_team_id_idx on player (team_id);
