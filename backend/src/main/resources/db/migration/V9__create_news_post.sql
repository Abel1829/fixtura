-- News posts, written by an organizer and shown on the public pages.
-- A post can be about one of the organizer's tournaments. If that tournament is deleted, the post stays.
create table news_post (
    id            bigserial    primary key,
    organizer_id  bigint       not null references app_user (id),
    tournament_id bigint       references tournament (id) on delete set null,
    title         varchar(150) not null,
    body          text         not null,
    created_at    timestamptz  not null default now(),
    updated_at    timestamptz  not null default now(),
    constraint news_post_title_check check (length(trim(title)) > 0),
    constraint news_post_body_check check (length(trim(body)) > 0)
);

create index news_post_organizer_idx on news_post (organizer_id, created_at desc);
create index news_post_created_idx on news_post (created_at desc);
create index news_post_tournament_idx on news_post (tournament_id);
