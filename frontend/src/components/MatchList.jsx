import { Link } from "react-router-dom";
import { api } from "../api.js";
import { formatTime, StatusBadge, teamName } from "../ui.jsx";

// The matches of a tournament, with the referee of each match.
export default function MatchList({ matches, referees, onChanged, onError }) {
  async function assign(match, refereeId) {
    onError("");
    try {
      await api("/api/matches/" + match.id + "/referee", { method: "PUT", body: { refereeId: Number(refereeId) } });
      onChanged();
    } catch (e) {
      onError(e.message);
    }
  }

  return (
    <>
      <h3>Matches</h3>
      <div className="scroll">
        <table>
          <thead>
            <tr><th>Round</th><th>Time</th><th>Pitch</th><th>Match</th><th>Status</th><th>Referee</th></tr>
          </thead>
          <tbody>
            {matches.map((m) => {
              const ready = m.homeTeam && m.awayTeam;
              return (
                <tr key={m.id}>
                  <td>{m.round}</td>
                  <td>{formatTime(m.startsAt)}</td>
                  <td>{m.pitchName}</td>
                  <td><Link to={"/matches/" + m.id}>{teamName(m.homeTeam)} v {teamName(m.awayTeam)}</Link></td>
                  <td><StatusBadge status={m.status} /></td>
                  <td>
                    {m.status === "SCHEDULED" && ready ? (
                      <select aria-label="Referee" value={m.refereeId ?? ""} onChange={(e) => assign(m, e.target.value)}>
                        <option value="" disabled>Choose…</option>
                        {referees.map((r) => <option key={r.id} value={r.id}>{r.displayName}</option>)}
                      </select>
                    ) : (
                      referees.find((r) => r.id === m.refereeId)?.displayName ?? "–"
                    )}
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
    </>
  );
}
