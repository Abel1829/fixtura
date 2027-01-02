export function ErrorNote({ message }) {
  return message ? <p className="error" role="alert">{message}</p> : null;
}

export function Empty({ children }) {
  return <p className="empty">{children}</p>;
}

export function formatTime(iso) {
  return new Date(iso).toLocaleString([], {
    weekday: "short", day: "numeric", month: "short", hour: "2-digit", minute: "2-digit",
  });
}

// datetime-local inputs want "2027-01-05T14:30" in local time.
export function toLocalInput(iso) {
  const date = new Date(iso);
  const pad = (n) => String(n).padStart(2, "0");
  return date.getFullYear() + "-" + pad(date.getMonth() + 1) + "-" + pad(date.getDate())
    + "T" + pad(date.getHours()) + ":" + pad(date.getMinutes());
}

export const STATUS = {
  DRAFT: "Draft", RUNNING: "Running", FINISHED: "Finished",
  SCHEDULED: "Scheduled", FIRST_HALF: "First half", HALF_TIME: "Half-time", SECOND_HALF: "Second half",
};

export const EVENT_TYPES = {
  GOAL: "Goal", OWN_GOAL: "Own goal", YELLOW_CARD: "Yellow card", RED_CARD: "Red card", SUBSTITUTION: "Substitution",
};

export function StatusBadge({ status }) {
  return <span className={"badge " + status.toLowerCase()}>{STATUS[status] || status}</span>;
}

export const teamName = (name) => name || "To be decided";

// Same names as the backend gives to the rounds of a bracket.
export function roundName(round, totalRounds) {
  const teamsLeft = 2 ** (totalRounds - round + 1);
  if (teamsLeft === 2) return "Final";
  if (teamsLeft === 4) return "Semi-finals";
  if (teamsLeft === 8) return "Quarter-finals";
  return "Round of " + teamsLeft;
}

// Puts the matches of a knockout into rounds, for the bracket.
export function groupRounds(matches) {
  const total = Math.max(...matches.map((m) => m.round));
  return Array.from({ length: total }, (_, i) => ({
    round: i + 1,
    name: roundName(i + 1, total),
    matches: matches.filter((m) => m.round === i + 1),
  }));
}
