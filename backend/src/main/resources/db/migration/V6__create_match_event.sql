alter table match add column finished_at timestamptz;

-- one thing that happened in a match: a goal, a card or a substitution
create table match_event (
    id              bigserial   primary key,
    match_id        bigint      not null references match (id) on delete cascade,
    -- the team of the player at the moment the event was recorded
    team_id         bigint      not null references team (id),
    player_id       bigint      not null references player (id),
    -- only for a substitution: the player who comes on
    other_player_id bigint      references player (id),
    event_type      varchar(20) not null,
    minute          integer     not null,
    added_minute    integer     not null default 0,
    created_at      timestamptz not null default now(),

    constraint match_event_type_check
        check (event_type in ('GOAL', 'OWN_GOAL', 'YELLOW_CARD', 'RED_CARD', 'SUBSTITUTION')),
    constraint match_event_minute_check check (minute between 0 and 130),
    constraint match_event_added_minute_check check (added_minute between 0 and 30),
    constraint match_event_substitution_check
        check ((event_type = 'SUBSTITUTION' and other_player_id is not null and other_player_id <> player_id)
            or (event_type <> 'SUBSTITUTION' and other_player_id is null))
);

create index match_event_match_id_idx on match_event (match_id);
create index match_event_player_id_idx on match_event (player_id);
