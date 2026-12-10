-- needed for the rule that two matches cannot overlap on one pitch (see below)
create extension if not exists btree_gist;

create table match (
    id           bigserial   primary key,
    tournament_id bigint     not null references tournament (id) on delete cascade,
    pitch_id     bigint      not null references pitch (id),
    home_entry_id bigint     references entry (id),
    away_entry_id bigint     references entry (id),
    referee_id   bigint      references app_user (id),
    round_number integer     not null,
    starts_at    timestamptz not null,
    ends_at      timestamptz not null,
    status       varchar(20) not null default 'SCHEDULED',
    created_at   timestamptz not null default now(),

    constraint match_status_check
        check (status in ('SCHEDULED', 'FIRST_HALF', 'HALF_TIME', 'SECOND_HALF', 'FINISHED')),
    constraint match_round_check check (round_number >= 1),
    constraint match_times_check check (ends_at > starts_at),
    constraint match_teams_differ_check
        check (home_entry_id is null or away_entry_id is null or home_entry_id <> away_entry_id),

    -- A pitch cannot host two matches at the same time. The database itself refuses a match whose
    -- time overlaps another match on the same pitch. A match may start when the other one ends.
    constraint match_no_overlap_on_pitch
        exclude using gist (pitch_id with =, tstzrange(starts_at, ends_at) with &&)
);

create index match_tournament_id_idx on match (tournament_id);
create index match_home_entry_idx on match (home_entry_id);
create index match_away_entry_idx on match (away_entry_id);
