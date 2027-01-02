import { Link } from "react-router-dom";
import { formatTime, StatusBadge, teamName } from "../ui.jsx";

// rounds: [{ round, name, matches }]. The public matches also have a score and the penalties.
export default function Bracket({ rounds, linkBase }) {
  return (
    <>
      <h3>Bracket</h3>
      <div className="bracket">
        {rounds.map((r) => (
          <div className="bracket-round" key={r.round}>
            <h4>{r.name}</h4>
            {r.matches.map((m) => {
              const started = m.homeScore !== undefined && m.status !== "SCHEDULED";
              const pens = m.homePenalties != null ? " (" + m.homePenalties + "–" + m.awayPenalties + " pens)" : "";
              return (
                <Link to={linkBase + m.id} className="bracket-match" key={m.id}>
                  <span className={"team-line " + (m.homeTeam ? "" : "muted")}>
                    <span>{teamName(m.homeTeam)}</span>{started && <strong>{m.homeScore}</strong>}
                  </span>
                  <span className={"team-line " + (m.awayTeam ? "" : "muted")}>
                    <span>{teamName(m.awayTeam)}</span>{started && <strong>{m.awayScore}</strong>}
                  </span>
                  {pens && <small>{pens}</small>}
                  <small className="muted">{formatTime(m.startsAt)} · {m.pitchName}</small>
                  <StatusBadge status={m.status} />
                </Link>
              );
            })}
          </div>
        ))}
      </div>
    </>
  );
}
