import { Link } from "react-router-dom";

export function newsDate(iso) {
  return new Date(iso).toLocaleDateString([], { day: "numeric", month: "short", year: "numeric" });
}

// A short look at one post. The whole card opens the article.
export default function NewsCard({ post }) {
  const snippet = post.body.length > 160 ? post.body.slice(0, 160).trimEnd() + "…" : post.body;
  return (
    <li className="news-card">
      <Link to={"/watch/news/" + post.id}>
        {post.tournamentName && <span className="tag">{post.tournamentName}</span>}
        <strong>{post.title}</strong>
        <span className="snippet">{snippet}</span>
        <small className="muted">{newsDate(post.publishedAt)}</small>
      </Link>
    </li>
  );
}
