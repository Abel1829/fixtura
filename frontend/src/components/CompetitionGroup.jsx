import { Link } from "react-router-dom";
import MatchRow from "./MatchRow.jsx";

// A competition header with a star to follow it, and its matches below.
export default function CompetitionGroup({ group, favourites }) {
  const followed = favourites.has(group.tournamentId);
  return (
    <section className="competition">
      <header>
        <Link to={"/watch/t/" + group.tournamentId} className="name">{group.name}</Link>
        <button
          className={"star" + (followed ? " on" : "")}
          onClick={() => favourites.toggle(group.tournamentId)}
          aria-pressed={followed}
          aria-label={(followed ? "Stop following " : "Follow ") + group.name}
          title={followed ? "Following" : "Follow this competition"}
        >
          {followed ? "★" : "☆"}
        </button>
      </header>
      <ul className="match-rows">
        {group.matches.map((match) => <MatchRow key={match.id} match={match} />)}
      </ul>
    </section>
  );
}
