import { EVENT_TYPES } from "../ui.jsx";

// The events of a match in the order of the minute.
export default function Timeline({ events, teamOf, onRemove }) {
  return (
    <>
      <h3>Events</h3>
      {events.length === 0 && <p className="muted">Nothing has happened yet.</p>}
      <ul className="list">
        {events.map((e) => (
          <li key={e.id}>
            <div>
              <strong>{e.minute}{e.addedMinute > 0 ? "+" + e.addedMinute : ""}'</strong> {EVENT_TYPES[e.type]} – {e.playerName}
              {e.otherPlayerName && <> for {e.otherPlayerName}</>}
              {teamOf?.(e) && <span className="muted"> ({teamOf(e)})</span>}
            </div>
            {onRemove && <button className="link danger" onClick={() => onRemove(e)}>Remove</button>}
          </li>
        ))}
      </ul>
    </>
  );
}
