import { useState } from "react";
import { toLocalInput } from "../ui.jsx";

// Used to create a tournament and to change a draft.
export default function TournamentForm({ initial, submitLabel, onSubmit, onCancel }) {
  const [form, setForm] = useState({
    name: initial?.name ?? "",
    format: initial?.format ?? "LEAGUE",
    doubleRound: initial?.doubleRound ?? false,
    firstKickoff: initial ? toLocalInput(initial.firstKickoff) : "",
    matchMinutes: initial?.matchMinutes ?? 90,
    breakMinutes: initial?.breakMinutes ?? 15,
  });
  const set = (field) => (e) => setForm({ ...form, [field]: e.target.value });

  function submit(event) {
    event.preventDefault();
    onSubmit({
      name: form.name,
      format: form.format,
      doubleRound: form.format === "LEAGUE" && form.doubleRound,
      firstKickoff: new Date(form.firstKickoff).toISOString(),
      matchMinutes: Number(form.matchMinutes),
      breakMinutes: Number(form.breakMinutes),
    });
  }

  return (
    <form className="grid-form" onSubmit={submit}>
      <label>Name<input value={form.name} onChange={set("name")} required maxLength={100} /></label>
      <label>Format
        <select value={form.format} onChange={set("format")}>
          <option value="LEAGUE">League (everyone plays everyone)</option>
          <option value="KNOCKOUT">Knockout (winners go through)</option>
        </select>
      </label>
      <label>First kick-off<input type="datetime-local" value={form.firstKickoff} onChange={set("firstKickoff")} required /></label>
      <label>Match length (minutes)<input type="number" min="10" max="180" value={form.matchMinutes} onChange={set("matchMinutes")} required /></label>
      <label>Break between matches (minutes)<input type="number" min="0" max="120" value={form.breakMinutes} onChange={set("breakMinutes")} required /></label>
      {form.format === "LEAGUE" && (
        <label className="check">
          <input type="checkbox" checked={form.doubleRound} onChange={(e) => setForm({ ...form, doubleRound: e.target.checked })} />
          Every team plays every other team twice
        </label>
      )}
      <div className="actions">
        <button className="primary">{submitLabel}</button>
        {onCancel && <button type="button" className="link" onClick={onCancel}>Cancel</button>}
      </div>
    </form>
  );
}
