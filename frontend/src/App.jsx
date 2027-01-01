import { Link, Navigate, NavLink, Route, Routes } from "react-router-dom";
import { useAuth } from "./auth.jsx";
import Login from "./pages/Login.jsx";
import Home from "./pages/Home.jsx";
import Pitches from "./pages/Pitches.jsx";
import People from "./pages/People.jsx";
import Teams from "./pages/Teams.jsx";
import { MyTeamPage, TeamPlayersPage } from "./pages/Players.jsx";
import Tournaments from "./pages/Tournaments.jsx";
import TournamentDetail from "./pages/TournamentDetail.jsx";
import RefereeMatches from "./pages/RefereeMatches.jsx";
import MatchPage from "./pages/MatchPage.jsx";
import PublicSite from "./pages/PublicSite.jsx";
import News from "./pages/News.jsx";

const ROLE_NAMES = { ORGANIZER: "Organizer", REFEREE: "Referee", TEAM_MANAGER: "Team manager" };

const MENU = {
  ORGANIZER: [["/tournaments", "Tournaments"], ["/teams", "Teams"], ["/pitches", "Pitches"], ["/people", "People"], ["/news", "News"]],
  REFEREE: [["/referee", "My matches"]],
  TEAM_MANAGER: [["/my-team", "My team"]],
};

export default function App() {
  const { user, loading } = useAuth();

  if (loading) return <p className="center-note">Loading…</p>;

  return (
    <Routes>
      <Route path="/watch/*" element={<PublicSite />} />
      <Route path="/login" element={user ? <Navigate to="/" /> : <Login />} />
      <Route path="/*" element={user ? <StaffApp /> : <Navigate to="/watch" />} />
    </Routes>
  );
}

function StaffApp() {
  const { user, logout } = useAuth();

  const role = user.role;

  return (
    <div className="shell">
      <header className="topbar">
        <span className="brand">Fixtura</span>
        <nav>
          <NavLink to="/" end>Home</NavLink>
          {MENU[role].map(([to, label]) => <NavLink key={to} to={to}>{label}</NavLink>)}
        </nav>
        <div className="who">
          <Link to="/watch">Public site</Link>
          <span>{user.displayName}</span>
          <span className="role">{ROLE_NAMES[role]}</span>
          <button className="link" onClick={logout}>Log out</button>
        </div>
      </header>
      <main>
        <Routes>
          <Route path="/" element={<Home user={user} />} />
          {role === "ORGANIZER" && <>
            <Route path="/tournaments" element={<Tournaments />} />
            <Route path="/tournaments/:id" element={<TournamentDetail />} />
            <Route path="/teams" element={<Teams />} />
            <Route path="/teams/:id" element={<TeamPlayersPage />} />
            <Route path="/pitches" element={<Pitches />} />
            <Route path="/people" element={<People />} />
            <Route path="/news" element={<News />} />
            <Route path="/matches/:id" element={<MatchPage />} />
          </>}
          {role === "REFEREE" && <>
            <Route path="/referee" element={<RefereeMatches />} />
            <Route path="/matches/:id" element={<MatchPage />} />
          </>}
          {role === "TEAM_MANAGER" && <Route path="/my-team" element={<MyTeamPage />} />}
          <Route path="*" element={<Navigate to="/" />} />
        </Routes>
      </main>
    </div>
  );
}
