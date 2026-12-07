package backend.demo.controller;

import backend.demo.config.SecurityUtils;
import backend.demo.dto.AdminDtos.*;
import backend.demo.dto.CatalogDtos.*;
import backend.demo.service.AdminService;
import backend.demo.service.CatalogService;
import backend.demo.service.UserActivityService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api")
public class SeriesController {

    private final CatalogService catalogService;
    private final AdminService adminService;
    private final UserActivityService activityService;

    public SeriesController(
            CatalogService catalogService,
            AdminService adminService,
            UserActivityService activityService) {
        this.catalogService = catalogService;
        this.adminService = adminService;
        this.activityService = activityService;
    }

    private static final List<String> SERIES_GENRES = List.of(
            "All", "Action", "Romance", "Horror", "Drama", "Sci-fi", "Documentary", "Thriller");

    @GetMapping("/series")
    public ResponseEntity<List<MediaResponse>> getSeriesList(
            @RequestParam(required = false) String q,
            @RequestParam(required = false, defaultValue = "All") String genre,
            @RequestParam(required = false, defaultValue = "All") String language,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false, defaultValue = "Person") String profileId) {
        return ResponseEntity.ok(catalogService.getSeriesList(q, genre, language, year, SecurityUtils.optionalUserId(), profileId));
    }

    @GetMapping("/series/genres")
    public ResponseEntity<List<String>> getSeriesGenres() {
        return ResponseEntity.ok(SERIES_GENRES);
    }

    @GetMapping("/series/genre/{genre}")
    public ResponseEntity<List<MediaResponse>> getSeriesByGenre(
            @PathVariable String genre,
            @RequestParam(required = false) String q,
            @RequestParam(required = false, defaultValue = "All") String language,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false, defaultValue = "Person") String profileId) {
        return ResponseEntity.ok(catalogService.getSeriesList(q, genre, language, year, SecurityUtils.optionalUserId(), profileId));
    }

    @GetMapping("/series/{id}")
    public ResponseEntity<SeriesDetailsResponse> getSeriesDetails(
            @PathVariable String id,
            @RequestParam(required = false, defaultValue = "Person") String profileId) {
        return ResponseEntity.ok(catalogService.getSeriesDetails(id, SecurityUtils.optionalUserId(), profileId));
    }

    @PostMapping("/series")
    public ResponseEntity<MediaResponse> createSeries(@Valid @RequestBody CreateContentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.createContent(request));
    }

    @PutMapping("/series/{id}")
    public ResponseEntity<MediaAssetsResponse> updateSeries(
            @PathVariable String id,
            @Valid @RequestBody UpdateContentRequest request) {
        return ResponseEntity.ok(adminService.updateContentMetadata(id, request));
    }

    @PatchMapping("/series/{id}/publish")
    public ResponseEntity<MediaResponse> toggleSeriesPublish(@PathVariable String id) {
        return ResponseEntity.ok(adminService.togglePublish(id));
    }

    @DeleteMapping("/series/{id}")
    public ResponseEntity<Void> deleteSeries(@PathVariable String id) {
        adminService.deleteContent(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/series/{id}/seasons")
    public ResponseEntity<List<SeasonResponse>> getSeriesSeasons(
            @PathVariable String id,
            @RequestParam(required = false, defaultValue = "Person") String profileId) {
        return ResponseEntity.ok(catalogService.getPublishedSeasons(id, SecurityUtils.optionalUserId(), profileId));
    }

    @PostMapping("/series/{seriesId}/seasons")
    public ResponseEntity<SeasonResponse> createSeason(
            @PathVariable String seriesId,
            @Valid @RequestBody SeasonRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.createSeason(seriesId, request));
    }

    @PutMapping("/seasons/{seasonId}")
    public ResponseEntity<SeasonResponse> updateSeason(
            @PathVariable Long seasonId,
            @RequestBody SeasonRequest request) {
        return ResponseEntity.ok(adminService.updateSeason(seasonId, request));
    }

    @DeleteMapping("/seasons/{seasonId}")
    public ResponseEntity<Void> deleteSeason(@PathVariable Long seasonId) {
        adminService.deleteSeason(seasonId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/seasons/{seasonId}/episodes")
    public ResponseEntity<List<EpisodeResponse>> getSeasonEpisodes(
            @PathVariable Long seasonId,
            @RequestParam(required = false, defaultValue = "Person") String profileId) {
        return ResponseEntity.ok(catalogService.getPublishedEpisodesForSeason(
                seasonId, SecurityUtils.optionalUserId(), profileId));
    }

    @PostMapping(value = "/seasons/{seasonId}/episodes", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<EpisodeResponse> createEpisode(
            @PathVariable Long seasonId,
            @RequestParam(value = "episodeNumber", required = false) Integer episodeNumber,
            @RequestParam("title") String title,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "originalLanguage", required = false, defaultValue = "English") String originalLanguage,
            @RequestParam(value = "published", required = false, defaultValue = "true") Boolean published,
            @RequestParam(value = "thumbnailFile", required = false) MultipartFile thumbnailFile,
            @RequestParam(value = "videoFile", required = false) MultipartFile videoFile) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.createEpisode(
                seasonId, episodeNumber, title, description, null, originalLanguage, published, thumbnailFile, videoFile));
    }

    @PutMapping("/episodes/{episodeId}")
    public ResponseEntity<EpisodeResponse> updateEpisode(
            @PathVariable Long episodeId,
            @RequestBody EpisodeUpdateRequest request) {
        return ResponseEntity.ok(adminService.updateEpisode(episodeId, request));
    }

    @PatchMapping("/episodes/{episodeId}/publish")
    public ResponseEntity<EpisodeResponse> toggleEpisodePublish(@PathVariable Long episodeId) {
        return ResponseEntity.ok(adminService.toggleEpisodePublish(episodeId));
    }

    @DeleteMapping("/episodes/{episodeId}")
    public ResponseEntity<Void> deleteEpisode(@PathVariable Long episodeId) {
        adminService.deleteEpisode(episodeId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/episodes/{episodeId}/stream")
    public ResponseEntity<EpisodePlaybackStreamResponse> getEpisodeStream(
            @PathVariable Long episodeId,
            @RequestParam(required = false, defaultValue = "Person") String profileId) {
        return ResponseEntity.ok(catalogService.getEpisodePlaybackStream(
                SecurityUtils.requireUserId(), episodeId, profileId));
    }

    @PutMapping("/episodes/{episodeId}/progress")
    public ResponseEntity<PlaybackStateResponse> updateEpisodeProgress(
            @PathVariable Long episodeId,
            @Valid @RequestBody UpdatePlaybackProgressRequest request) {
        return ResponseEntity.ok(activityService.updateEpisodeProgress(
                SecurityUtils.requireUserId(), episodeId, request));
    }

    @PutMapping("/episodes/{episodeId}/tracks")
    public ResponseEntity<EpisodePlaybackStreamResponse> updateEpisodeTracks(
            @PathVariable Long episodeId,
            @RequestBody(required = false) UpdatePlaybackTracksRequest request) {
        String profileId = request != null && request.profileId() != null ? request.profileId() : "Person";
        activityService.updateEpisodeTracks(SecurityUtils.requireUserId(), episodeId, request);
        return ResponseEntity.ok(catalogService.getEpisodePlaybackStream(
                SecurityUtils.requireUserId(), episodeId, profileId));
    }

    @GetMapping(value = "/episodes/{episodeId}/subtitles.vtt", produces = "text/vtt")
    public ResponseEntity<String> getEpisodeSubtitlesVtt(
            @PathVariable Long episodeId,
            @RequestParam(required = false, defaultValue = "English") String lang) {
        return ResponseEntity.ok(activityService.getEpisodeWebVttSubtitles(episodeId, lang));
    }

    @GetMapping("/episodes/{episodeId}/hls/{*assetPath}")
    public ResponseEntity<Resource> streamEpisodeHlsAsset(
            @PathVariable Long episodeId,
            @PathVariable String assetPath) {
        Long userId = SecurityUtils.requireUserId();
        Resource resource = activityService.loadHlsAsset("ep-" + episodeId, assetPath, userId, SecurityUtils.isAdmin());
        return UserActivityController.buildHlsResponse(resource, assetPath);
    }
}
