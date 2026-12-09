create table tournament (
    id            bigserial    primary key,
    organizer_id  bigint       not null references app_user (id),
    name          varchar(100) not null,
    format        varchar(20)  not null,
    double_round  boolean      not null default false,
    first_kickoff timestamptz  not null,
    match_minutes integer      not null,
    break_minutes integer      not null,
    status        varchar(20)  not null default 'DRAFT',
    created_at    timestamptz  not null default now(),

    constraint tournament_format_check check (format in ('LEAGUE', 'KNOCKOUT')),
    constraint tournament_status_check check (status in ('DRAFT', 'RUNNING', 'FINISHED')),
    constraint tournament_match_minutes_check check (match_minutes between 10 and 180),
    constraint tournament_break_minutes_check check (break_minutes between 0 and 120),
    -- a double round (everybody plays everybody twice) only makes sense in a league
    constraint tournament_double_round_check check (not double_round or format = 'LEAGUE')
);

-- an organizer cannot have two tournaments with the same name, whatever the capitals
create unique index tournament_organizer_name_idx on tournament (organizer_id, lower(name));

create index tournament_organizer_id_idx on tournament (organizer_id);

-- the pitches that the organizer chose for a tournament
create table tournament_pitch (
    id            bigserial primary key,
    tournament_id bigint    not null references tournament (id) on delete cascade,
    pitch_id      bigint    not null references pitch (id),

    constraint tournament_pitch_unique unique (tournament_id, pitch_id)
);

-- a team that takes part in a tournament, with a seed that decides the byes in a knockout
create table entry (
    id            bigserial primary key,
    tournament_id bigint    not null references tournament (id) on delete cascade,
    team_id       bigint    not null references team (id),
    seed          integer   not null,

    constraint entry_seed_check check (seed >= 1),
    constraint entry_team_unique unique (tournament_id, team_id),
    constraint entry_seed_unique unique (tournament_id, seed)
);

create index entry_team_id_idx on entry (team_id);
