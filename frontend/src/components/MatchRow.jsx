import { Link } from "react-router-dom";
import { clock, IN_PLAY, SHORT_STATUS } from "../pub.js";
import { teamName } from "../ui.jsx";

// One match in a list: time or status on the left, the two teams with the score between them.
export default function MatchRow({ match }) {
  const live = IN_PLAY.includes(match.status);
  const started = match.status !== "SCHEDULED";
  const shootout = match.homePenalties != null && match.awayPenalties != null;

  return (
    <li>
      <Link to={"/watch/m/" + match.id} className={"match-row" + (live ? " live" : "")}>
        <span className="when">{started ? SHORT_STATUS[match.status] : clock(match.startsAt)}</span>
        <span className={"team home" + (match.homeTeam ? "" : " tbd")}>{teamName(match.homeTeam)}</span>
        <span className="result">
          {started ? <><b>{match.homeScore}</b><span>–</span><b>{match.awayScore}</b></> : <span className="dash">–</span>}
          {shootout && <small>({match.homePenalties}–{match.awayPenalties} p)</small>}
        </span>
        <span className={"team away" + (match.awayTeam ? "" : " tbd")}>{teamName(match.awayTeam)}</span>
      </Link>
    </li>
  );
}
