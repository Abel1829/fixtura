import { formatTime, StatusBadge, teamName } from "../ui.jsx";

export default function Scoreboard({ match, homeScore, awayScore, homePenalties, awayPenalties }) {
  const shootout = homePenalties != null && awayPenalties != null;
  return (
    <>
      <div className="scoreboard">
        <div className="side">{teamName(match.homeTeam)}</div>
        <div className="score" aria-label="Score">
          {homeScore} – {awayScore}
          {shootout && <small className="pens">{homePenalties} – {awayPenalties} on penalties</small>}
        </div>
        <div className="side">{teamName(match.awayTeam)}</div>
      </div>
      <p className="center muted">
        <StatusBadge status={match.status} /> {formatTime(match.startsAt)} · {match.pitchName}
      </p>
    </>
  );
}
