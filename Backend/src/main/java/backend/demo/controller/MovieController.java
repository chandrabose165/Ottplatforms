package backend.demo.controller;

import backend.demo.config.SecurityUtils;
import backend.demo.dto.AdminDtos.*;
import backend.demo.dto.CatalogDtos.*;
import backend.demo.dto.FeatureDtos.*;
import backend.demo.service.AdminService;
import backend.demo.service.CatalogService;
import backend.demo.service.UserActivityService;
import jakarta.validation.Valid;
import java.util.Arrays;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/movies")
public class MovieController {

    private final CatalogService catalogService;
    private final AdminService adminService;
    private final UserActivityService activityService;

    public MovieController(
            CatalogService catalogService,
            AdminService adminService,
            UserActivityService activityService) {
        this.catalogService = catalogService;
        this.adminService = adminService;
        this.activityService = activityService;
    }

    private static final List<String> MOVIE_GENRES = List.of(
            "All", "Action", "Romance", "Horror", "Drama", "Sci-fi", "Documentary", "Thriller");

    @GetMapping
    public ResponseEntity<List<MediaResponse>> getMovies(
            @RequestParam(required = false) String q,
            @RequestParam(required = false, defaultValue = "All") String genre,
            @RequestParam(required = false, defaultValue = "All") String language,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false, defaultValue = "Person") String profileId) {
        return ResponseEntity.ok(catalogService.getMovies(q, genre, language, year, SecurityUtils.optionalUserId(), profileId));
    }

    @GetMapping("/genres")
    public ResponseEntity<List<String>> getMovieGenres() {
        return ResponseEntity.ok(MOVIE_GENRES);
    }

    @GetMapping("/genre/{genre}")
    public ResponseEntity<List<MediaResponse>> getMoviesByGenre(
            @PathVariable String genre,
            @RequestParam(required = false) String q,
            @RequestParam(required = false, defaultValue = "All") String language,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false, defaultValue = "Person") String profileId) {
        return ResponseEntity.ok(catalogService.getMovies(q, genre, language, year, SecurityUtils.optionalUserId(), profileId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<MediaResponse> getMovieById(
            @PathVariable String id,
            @RequestParam(required = false, defaultValue = "Person") String profileId) {
        return ResponseEntity.ok(catalogService.getMediaById(id, SecurityUtils.optionalUserId(), profileId));
    }

    @GetMapping("/{id}/details")
    public ResponseEntity<MediaDetailsResponse> getMovieDetails(
            @PathVariable String id,
            @RequestParam(required = false, defaultValue = "Person") String profileId) {
        return ResponseEntity.ok(catalogService.getMediaDetails(id, SecurityUtils.optionalUserId(), profileId));
    }

    @GetMapping("/{movieId}/audio-tracks")
    public ResponseEntity<MovieAudioTracksResponse> getMovieAudioTracks(
            @PathVariable String movieId,
            @RequestParam(required = false, defaultValue = "Person") String profileId) {
        return ResponseEntity.ok(activityService.getMovieAudioTracks(
                movieId, SecurityUtils.optionalUserId(), profileId));
    }

    @GetMapping("/{movieId}/subtitles")
    public ResponseEntity<MovieSubtitleTracksResponse> getMovieSubtitles(
            @PathVariable String movieId,
            @RequestParam(required = false, defaultValue = "Person") String profileId) {
        return ResponseEntity.ok(activityService.getMovieSubtitleTracks(
                movieId, SecurityUtils.optionalUserId(), profileId));
    }

    @GetMapping("/{movieId}/stream")
    public ResponseEntity<PlaybackStreamResponse> getMovieStream(
            @PathVariable String movieId,
            @RequestParam(required = false, defaultValue = "Person") String profileId,
            @RequestParam(required = false) String quality,
            @RequestParam(required = false) String audio,
            @RequestParam(required = false) String subs) {
        return ResponseEntity.ok(activityService.getPlaybackStream(
                SecurityUtils.optionalUserId(), movieId, profileId, quality, audio, subs));
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<MediaAssetsResponse> uploadMovie(
            @RequestParam("title") String title,
            @RequestParam(value = "genre", required = false, defaultValue = "Action") String genre,
            @RequestParam(value = "description", required = false, defaultValue = "") String description,
            @RequestParam(value = "year", required = false) Integer year,
            @RequestParam(value = "originalLanguage", required = false, defaultValue = "Telugu") String originalLanguage,
            @RequestParam(value = "languages", required = false) String languagesCsv,
            @RequestParam(value = "rating", required = false, defaultValue = "7.5") String rating,
            @RequestParam(value = "durationMinutes", required = false) Integer durationMinutes,
            @RequestParam(value = "imageUrl", required = false) String imageUrl,
            @RequestParam(value = "posterFile", required = false) MultipartFile posterFile,
            @RequestParam(value = "backdropFile", required = false) MultipartFile backdropFile,
            @RequestParam(value = "trailerFile", required = false) MultipartFile trailerFile,
            @RequestParam(value = "videoFile", required = false) MultipartFile videoFile,
            @RequestParam(value = "published", required = false, defaultValue = "true") Boolean published,
            @RequestParam(value = "country", required = false) String country,
            @RequestParam(value = "ageRating", required = false) String ageRating,
            @RequestParam(value = "kidsFriendly", required = false) Boolean kidsFriendly,
            @RequestParam(value = "contentCategory", required = false) String contentCategory,
            @RequestParam(value = "targetAgeGroup", required = false) String targetAgeGroup,
            @RequestParam(value = "accessTier", required = false) String accessTier,
            @RequestParam(value = "backdropUrl", required = false) String backdropUrl,
            @RequestParam(value = "trailerUrl", required = false) String trailerUrl,
            @RequestParam(value = "thumbnailUrl", required = false) String thumbnailUrl,
            @RequestParam(value = "thumbnailFile", required = false) MultipartFile thumbnailFile,
            @RequestParam(value = "tags", required = false) String tagsCsv,
            @RequestParam(value = "featured", required = false) Boolean featured,
            @RequestParam(value = "imdb", required = false) String imdb,
            @RequestParam(value = "publishAt", required = false) String publishAt,
            @RequestParam(value = "availableUntil", required = false) String availableUntil) {
        List<String> langs = (languagesCsv != null && !languagesCsv.isBlank())
                ? Arrays.stream(languagesCsv.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList()
                : List.of(originalLanguage);
        List<String> tagList = (tagsCsv != null && !tagsCsv.isBlank())
                ? Arrays.stream(tagsCsv.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList()
                : List.of();
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.uploadContentWithVideo(
                title, "Movie", genre, description, year, originalLanguage, langs, rating,
                durationMinutes, null, null, null, null, null,
                imageUrl, posterFile, videoFile, published, country, ageRating,
                kidsFriendly, contentCategory, targetAgeGroup, backdropFile, trailerFile,
                accessTier, backdropUrl, trailerUrl, publishAt, availableUntil,
                thumbnailUrl, thumbnailFile, tagList, featured, imdb));
    }

    @PutMapping("/{id}")
    public ResponseEntity<MediaAssetsResponse> updateMovie(
            @PathVariable String id,
            @Valid @RequestBody UpdateContentRequest request) {
        return ResponseEntity.ok(adminService.updateContentMetadata(id, request));
    }

    @PatchMapping("/{id}/publish")
    public ResponseEntity<MediaResponse> toggleMoviePublish(@PathVariable String id) {
        return ResponseEntity.ok(adminService.togglePublish(id));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteMovie(@PathVariable String id) {
        adminService.deleteContent(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/{id}/backdrop", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<MediaAssetsResponse> uploadMovieBackdrop(
            @PathVariable String id,
            @RequestParam("file") MultipartFile backdropFile) {
        return ResponseEntity.ok(adminService.uploadBackdropForContent(id, backdropFile));
    }

    @PostMapping(value = "/{id}/trailer", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<MediaAssetsResponse> uploadMovieTrailer(
            @PathVariable String id,
            @RequestParam("file") MultipartFile trailerFile) {
        return ResponseEntity.ok(adminService.uploadTrailerForContent(id, trailerFile));
    }
}
