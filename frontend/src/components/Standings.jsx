import { api } from "../api.js";
import { useLoad, usePolling } from "../hooks.js";
import { ErrorNote } from "../ui.jsx";

// The league table. The staff and the public pages both use it, with their own address.
export default function Standings({ url, auth = true }) {
  const { data: rows, error, reload } = useLoad(() => api(url, { auth }), [url]);
  usePolling(reload, 15);

  return (
    <>
      <h3>Table</h3>
      <ErrorNote message={error} />
      {rows && (
        <div className="scroll">
          <table>
            <thead>
              <tr><th>#</th><th>Team</th><th>P</th><th>W</th><th>D</th><th>L</th><th>GF</th><th>GA</th><th>GD</th><th>Pts</th></tr>
            </thead>
            <tbody>
              {rows.map((r) => (
                <tr key={r.entryId}>
                  <td>{r.position}</td><td>{r.teamName}</td><td>{r.played}</td><td>{r.won}</td><td>{r.drawn}</td>
                  <td>{r.lost}</td><td>{r.goalsFor}</td><td>{r.goalsAgainst}</td><td>{r.goalDifference}</td>
                  <td><strong>{r.points}</strong></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      <p className="hint">P played, W won, D drawn, L lost, GF goals for, GA goals against, GD goal difference, Pts points. Only finished matches count.</p>
    </>
  );
}
