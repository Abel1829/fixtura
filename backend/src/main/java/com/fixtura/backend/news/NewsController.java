package com.fixtura.backend.news;

import com.fixtura.backend.identity.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// The news of an organizer. The rule is on the class, so every method needs an organizer.
@RestController
@RequestMapping("/api/news")
@PreAuthorize("hasRole('ORGANIZER')")
public class NewsController {

    private final NewsService newsService;

    public NewsController(NewsService newsService) {
        this.newsService = newsService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public NewsResponse create(@AuthenticationPrincipal Jwt jwt, @RequestBody NewsRequest request) {
        return NewsResponse.from(newsService.create(
                organizerId(jwt), request.title(), request.body(), request.tournamentId()));
    }

    @GetMapping
    public List<NewsResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return newsService.list(organizerId(jwt)).stream().map(NewsResponse::from).toList();
    }

    @GetMapping("/{id}")
    public NewsResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return NewsResponse.from(newsService.get(organizerId(jwt), id));
    }

    @PutMapping("/{id}")
    public NewsResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                               @RequestBody NewsRequest request) {
        return NewsResponse.from(newsService.update(
                organizerId(jwt), id, request.title(), request.body(), request.tournamentId()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        newsService.delete(organizerId(jwt), id);
    }

    // The owner always comes from the signed token and never from the request.
    private Long organizerId(Jwt jwt) {
        return CurrentUser.from(jwt).id();
    }
}
