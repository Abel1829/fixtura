-- In a knockout, the winner of a match goes to a next match, as the home or as the away team.
alter table match add column next_match_id bigint references match (id);
alter table match add column next_match_slot varchar(4);

alter table match add constraint match_next_slot_check check (next_match_slot in ('HOME', 'AWAY'));
-- the next match and the place in it are given together, or not at all (the final has none)
alter table match add constraint match_next_consistent_check
    check ((next_match_id is null) = (next_match_slot is null));

create index match_next_match_idx on match (next_match_id);
