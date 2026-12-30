package com.fixtura.backend.news;

import com.fixtura.backend.tournaments.TournamentNotFoundException;
import com.fixtura.backend.tournaments.TournamentService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

// The rules for news. An organizer writes, changes and deletes only their own posts. Everybody can read them
// through the public pages, which use the two methods at the end.
@Service
public class NewsService {

    static final int MAX_TITLE_LENGTH = 150;
    static final int MAX_BODY_LENGTH = 5000;

    private final NewsPostRepository posts;
    private final TournamentService tournamentService;

    public NewsService(NewsPostRepository posts, TournamentService tournamentService) {
        this.posts = posts;
        this.tournamentService = tournamentService;
    }

    @Transactional
    public NewsPost create(Long organizerId, String title, String body, Long tournamentId) {
        String cleanTitle = cleanTitle(title);
        String cleanBody = cleanBody(body);
        checkTournament(organizerId, tournamentId);
        return posts.save(new NewsPost(organizerId, tournamentId, cleanTitle, cleanBody));
    }

    @Transactional(readOnly = true)
    public List<NewsPost> list(Long organizerId) {
        return posts.findByOrganizerIdOrderByCreatedAtDescIdDesc(organizerId);
    }

    @Transactional(readOnly = true)
    public NewsPost get(Long organizerId, Long postId) {
        return posts.findByIdAndOrganizerId(postId, organizerId).orElseThrow(NewsNotFoundException::new);
    }

    @Transactional
    public NewsPost update(Long organizerId, Long postId, String title, String body, Long tournamentId) {
        NewsPost post = get(organizerId, postId);
        String cleanTitle = cleanTitle(title);
        String cleanBody = cleanBody(body);
        checkTournament(organizerId, tournamentId);
        post.change(tournamentId, cleanTitle, cleanBody);
        return post;
    }

    @Transactional
    public void delete(Long organizerId, Long postId) {
        posts.delete(get(organizerId, postId));
    }

    // ---------- used by the public pages ----------

    // There is no check of who asks. The caller has already checked that the tournament may be seen.
    @Transactional(readOnly = true)
    public List<NewsPost> latest(Long tournamentId) {
        if (tournamentId == null) {
            return posts.findTop50ByOrderByCreatedAtDescIdDesc();
        }
        return posts.findTop50ByTournamentIdOrderByCreatedAtDescIdDesc(tournamentId);
    }

    @Transactional(readOnly = true)
    public NewsPost findPublic(Long postId) {
        return posts.findById(postId).orElseThrow(NewsNotFoundException::new);
    }

    // A post can only be about a tournament of the same organizer.
    private void checkTournament(Long organizerId, Long tournamentId) {
        if (tournamentId == null) {
            return;
        }
        try {
            tournamentService.get(organizerId, tournamentId);
        } catch (TournamentNotFoundException exception) {
            throw new InvalidNewsException("The tournament does not exist or does not belong to you");
        }
    }

    private String cleanTitle(String title) {
        if (title == null || title.isBlank()) {
            throw new InvalidNewsException("The title must not be empty");
        }
        String clean = title.trim();
        if (clean.length() > MAX_TITLE_LENGTH) {
            throw new InvalidNewsException("The title must have at most " + MAX_TITLE_LENGTH + " characters");
        }
        return clean;
    }

    private String cleanBody(String body) {
        if (body == null || body.isBlank()) {
            throw new InvalidNewsException("The text must not be empty");
        }
        String clean = body.trim();
        if (clean.length() > MAX_BODY_LENGTH) {
            throw new InvalidNewsException("The text must have at most " + MAX_BODY_LENGTH + " characters");
        }
        return clean;
    }
}
