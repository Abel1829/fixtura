create table pitch (
    id            bigserial    primary key,
    owner_id      bigint       not null references app_user (id),
    name          varchar(100) not null,
    location_name varchar(150) not null,
    created_at    timestamptz  not null default now()
);

-- an organizer cannot have two pitches with the same name, whatever the capitals
create unique index pitch_owner_name_idx on pitch (owner_id, lower(name));

create index pitch_owner_id_idx on pitch (owner_id);
