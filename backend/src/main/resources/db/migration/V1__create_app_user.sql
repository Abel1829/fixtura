create table app_user (
                          id            bigserial    primary key,
                          email         varchar(255) not null unique,
                          password_hash varchar(255) not null,
                          display_name  varchar(100) not null,
                          role          varchar(30)  not null,
                          organizer_id  bigint       references app_user (id),
                          created_at    timestamptz  not null default now(),

                          constraint app_user_role_check
                              check (role in ('ORGANIZER', 'REFEREE', 'TEAM_MANAGER')),

    -- an organizer has no organizer above them, every other user belongs to one
                          constraint app_user_organizer_check
                              check ((role = 'ORGANIZER' and organizer_id is null)
                                  or (role <> 'ORGANIZER' and organizer_id is not null))
);

create index app_user_organizer_id_idx on app_user (organizer_id);