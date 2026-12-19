-- The result of a penalty shoot-out, when a knockout match is level after the second half.
alter table match add column home_penalties integer;
alter table match add column away_penalties integer;

-- Both numbers are given together, or none. A shoot-out always has a winner.
alter table match add constraint match_penalties_check
    check ((home_penalties is null and away_penalties is null)
        or (home_penalties between 0 and 30
            and away_penalties between 0 and 30
            and home_penalties <> away_penalties));
