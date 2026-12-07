package backend.demo.controller;

import backend.demo.config.SecurityUtils;
import backend.demo.dto.AdminDtos.*;
import backend.demo.dto.AuthDtos.UserResponse;
import backend.demo.dto.CatalogDtos.*;
import backend.demo.dto.FeatureDtos.SportsEventResponse;
import backend.demo.dto.PaymentDtos.IssueRefundRequest;
import backend.demo.dto.PaymentDtos.ReconciliationSummaryResponse;
import backend.demo.dto.PaymentDtos.RefundRecordResponse;
import backend.demo.dto.PaymentDtos.WebhookEventLogResponse;
import backend.demo.service.AdminService;
import backend.demo.service.MediaProcessingService;
import backend.demo.service.PaymentReconciliationService;
import backend.demo.service.PaymentService;
import jakarta.validation.Valid;
import java.util.Arrays;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api")
public class AdminController {

    private final AdminService adminService;
    private final MediaProcessingService processingService;
    private final PaymentService paymentService;
    private final PaymentReconciliationService reconciliationService;

    public AdminController(
            AdminService adminService,
            MediaProcessingService processingService,
            PaymentService paymentService,
            PaymentReconciliationService reconciliationService) {
        this.adminService = adminService;
        this.processingService = processingService;
        this.paymentService = paymentService;
        this.reconciliationService = reconciliationService;
    }

    @GetMapping("/admin/dashboard")
    public ResponseEntity<DashboardResponse> getDashboard() {
        return ResponseEntity.ok(adminService.getDashboard());
    }

    @GetMapping("/admin/content")
    public ResponseEntity<List<MediaResponse>> getContent(@RequestParam(required = false) String q) {
        return ResponseEntity.ok(adminService.getContent(q));
    }

    @PostMapping("/admin/content")
    public ResponseEntity<MediaResponse> createContent(@Valid @RequestBody CreateContentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.createContent(request));
    }

    @PostMapping(value = "/admin/content/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<MediaAssetsResponse> uploadContent(
            @RequestParam("title") String title,
            @RequestParam(value = "type", required = false, defaultValue = "Movie") String type,
            @RequestParam(value = "genre", required = false, defaultValue = "Action") String genre,
            @RequestParam(value = "description", required = false, defaultValue = "") String description,
            @RequestParam(value = "year", required = false) Integer year,
            @RequestParam(value = "originalLanguage", required = false, defaultValue = "Telugu") String originalLanguage,
            @RequestParam(value = "languages", required = false) String languagesCsv,
            @RequestParam(value = "rating", required = false, defaultValue = "7.5") String rating,
            @RequestParam(value = "durationMinutes", required = false) Integer durationMinutes,
            @RequestParam(value = "duration", required = false) String duration,
            @RequestParam(value = "seasons", required = false) Integer seasons,
            @RequestParam(value = "episodes", required = false) Integer episodes,
            @RequestParam(value = "episodeDurationMinutes", required = false) Integer episodeDurationMinutes,
            @RequestParam(value = "seriesStatus", required = false) String seriesStatus,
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
                title, type, genre, description, year, originalLanguage, langs, rating,
                durationMinutes, duration, seasons, episodes, episodeDurationMinutes, seriesStatus,
                imageUrl, posterFile, videoFile, published, country, ageRating,
                kidsFriendly, contentCategory, targetAgeGroup, backdropFile, trailerFile,
                accessTier, backdropUrl, trailerUrl, publishAt, availableUntil,
                thumbnailUrl, thumbnailFile, tagList, featured, imdb));
    }

    @GetMapping("/admin/content/{id}/media")
    public ResponseEntity<MediaAssetsResponse> getMediaAssets(@PathVariable String id) {
        return ResponseEntity.ok(adminService.getMediaAssets(id));
    }

    @PutMapping("/admin/content/{id}")
    public ResponseEntity<MediaAssetsResponse> updateContent(
            @PathVariable String id,
            @Valid @RequestBody UpdateContentRequest request) {
        return ResponseEntity.ok(adminService.updateContentMetadata(id, request));
    }

    @PostMapping(value = "/admin/content/{id}/video", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<MediaAssetsResponse> uploadMovieVideo(
            @PathVariable String id,
            @RequestParam("file") MultipartFile videoFile) {
        return ResponseEntity.ok(adminService.uploadVideoForExistingContent(id, videoFile));
    }

    @PostMapping(value = "/admin/content/{id}/poster", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<MediaAssetsResponse> uploadMoviePoster(
            @PathVariable String id,
            @RequestParam("file") MultipartFile posterFile) {
        return ResponseEntity.ok(adminService.uploadPosterForExistingContent(id, posterFile));
    }

    @PostMapping(value = "/admin/content/{id}/backdrop", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<MediaAssetsResponse> uploadMovieBackdrop(
            @PathVariable String id,
            @RequestParam("file") MultipartFile backdropFile) {
        return ResponseEntity.ok(adminService.uploadBackdropForContent(id, backdropFile));
    }

    @PostMapping(value = "/admin/content/{id}/trailer", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<MediaAssetsResponse> uploadMovieTrailer(
            @PathVariable String id,
            @RequestParam("file") MultipartFile trailerFile) {
        return ResponseEntity.ok(adminService.uploadTrailerForContent(id, trailerFile));
    }

    @PostMapping(value = "/admin/content/{id}/thumbnail", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<MediaAssetsResponse> uploadContentThumbnail(
            @PathVariable String id,
            @RequestParam("file") MultipartFile thumbnailFile) {
        return ResponseEntity.ok(adminService.uploadThumbnailForContent(id, thumbnailFile));
    }

    @PostMapping("/admin/content/{id}/retry")
    public ResponseEntity<MediaAssetsResponse> retryProcessing(@PathVariable String id) {
        return ResponseEntity.ok(adminService.retryProcessing(id));
    }

    @GetMapping("/admin/content/{id}/audio")
    public ResponseEntity<List<PlayerAudioOption>> getAudioTracks(@PathVariable String id) {
        return ResponseEntity.ok(adminService.getMediaAssets(id).audioTracks());
    }

    @PostMapping(value = "/admin/content/{id}/audio", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<MediaAssetsResponse> addAudioTrack(
            @PathVariable String id,
            @RequestParam("file") MultipartFile audioFile,
            @RequestParam("languageCode") String languageCode,
            @RequestParam(value = "languageName", required = false) String languageName,
            @RequestParam(value = "trackName", required = false) String trackName,
            @RequestParam(value = "defaultTrack", required = false, defaultValue = "false") boolean defaultTrack,
            @RequestParam(value = "replace", required = false, defaultValue = "false") boolean replace) {
        processingService.addDubbedAudioTrack(id, audioFile, languageCode, languageName, trackName, defaultTrack, replace);
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.getMediaAssets(id));
    }

    @PatchMapping("/admin/content/{id}/audio/{trackId}/default")
    public ResponseEntity<MediaAssetsResponse> setDefaultAudioTrack(
            @PathVariable String id,
            @PathVariable Long trackId) {
        processingService.setDefaultAudioTrack(id, trackId);
        return ResponseEntity.ok(adminService.getMediaAssets(id));
    }

    @DeleteMapping("/admin/content/{id}/audio/{trackId}")
    public ResponseEntity<MediaAssetsResponse> removeAudioTrack(
            @PathVariable String id,
            @PathVariable Long trackId) {
        processingService.removeAudioTrack(id, trackId);
        return ResponseEntity.ok(adminService.getMediaAssets(id));
    }

    @PostMapping("/admin/content/{id}/audio/{trackId}/retry")
    public ResponseEntity<MediaAssetsResponse> retryContentAudioTrack(
            @PathVariable String id,
            @PathVariable Long trackId) {
        processingService.retryAudioTrack(id, trackId);
        return ResponseEntity.ok(adminService.getMediaAssets(id));
    }

    // --- ADMIN MOVIE MULTI-AUDIO TRACK APIs ---

    @PostMapping(value = "/admin/movies/{movieId}/audio-tracks", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AdminAudioTracksStatusResponse> uploadMovieAudioTrack(
            @PathVariable String movieId,
            @RequestParam("file") MultipartFile audioFile,
            @RequestParam("languageCode") String languageCode,
            @RequestParam(value = "languageName", required = false) String languageName,
            @RequestParam(value = "trackName", required = false) String trackName,
            @RequestParam(value = "defaultTrack", required = false, defaultValue = "false") boolean defaultTrack,
            @RequestParam(value = "replace", required = false, defaultValue = "false") boolean replace) {
        processingService.addDubbedAudioTrack(
                movieId, audioFile, languageCode, languageName, trackName, defaultTrack, replace);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(processingService.getAdminAudioTracksStatus(movieId));
    }

    @GetMapping("/admin/movies/{movieId}/audio-tracks")
    public ResponseEntity<List<AdminAudioTrackItem>> getAdminMovieAudioTracks(@PathVariable String movieId) {
        return ResponseEntity.ok(processingService.getAdminAudioTracks(movieId));
    }

    @PutMapping(value = "/admin/movies/{movieId}/audio-tracks/{trackId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AdminAudioTracksStatusResponse> replaceMovieAudioTrackMultipart(
            @PathVariable String movieId,
            @PathVariable Long trackId,
            @RequestParam(value = "file", required = false) MultipartFile audioFile,
            @RequestParam(value = "languageCode", required = false) String languageCode,
            @RequestParam(value = "languageName", required = false) String languageName,
            @RequestParam(value = "trackName", required = false) String trackName,
            @RequestParam(value = "defaultTrack", required = false) Boolean defaultTrack) {
        processingService.updateOrReplaceAudioTrack(
                movieId, trackId, audioFile, languageCode, languageName, trackName, defaultTrack);
        return ResponseEntity.ok(processingService.getAdminAudioTracksStatus(movieId));
    }

    @PutMapping(value = "/admin/movies/{movieId}/audio-tracks/{trackId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AdminAudioTracksStatusResponse> updateMovieAudioTrackJson(
            @PathVariable String movieId,
            @PathVariable Long trackId,
            @RequestBody(required = false) java.util.Map<String, Object> body) {
        String languageCode = body != null && body.get("languageCode") != null ? String.valueOf(body.get("languageCode")) : null;
        String languageName = body != null && body.get("languageName") != null ? String.valueOf(body.get("languageName")) : null;
        String trackName = body != null && body.get("trackName") != null ? String.valueOf(body.get("trackName")) : null;
        Boolean defaultTrack = body != null && body.get("defaultTrack") instanceof Boolean b ? b : null;
        processingService.updateOrReplaceAudioTrack(
                movieId, trackId, null, languageCode, languageName, trackName, defaultTrack);
        return ResponseEntity.ok(processingService.getAdminAudioTracksStatus(movieId));
    }

    @DeleteMapping("/admin/movies/{movieId}/audio-tracks/{trackId}")
    public ResponseEntity<Void> deleteMovieAudioTrack(
            @PathVariable String movieId,
            @PathVariable Long trackId) {
        processingService.removeAudioTrack(movieId, trackId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/admin/movies/{movieId}/audio-tracks/status")
    public ResponseEntity<AdminAudioTracksStatusResponse> getMovieAudioTracksStatus(@PathVariable String movieId) {
        return ResponseEntity.ok(processingService.getAdminAudioTracksStatus(movieId));
    }

    @PostMapping("/admin/movies/{movieId}/audio-tracks/{trackId}/retry")
    public ResponseEntity<AdminAudioTracksStatusResponse> retryMovieAudioTrack(
            @PathVariable String movieId,
            @PathVariable Long trackId) {
        processingService.retryAudioTrack(movieId, trackId);
        return ResponseEntity.ok(processingService.getAdminAudioTracksStatus(movieId));
    }

    @GetMapping("/admin/content/{id}/subtitles")
    public ResponseEntity<List<PlayerSubtitleOption>> getSubtitleTracks(@PathVariable String id) {
        return ResponseEntity.ok(adminService.getMediaAssets(id).subtitleTracks());
    }

    @PostMapping(value = "/admin/content/{id}/subtitles", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<MediaAssetsResponse> addSubtitleTrack(
            @PathVariable String id,
            @RequestParam("file") MultipartFile subtitleFile,
            @RequestParam("languageCode") String languageCode,
            @RequestParam(value = "languageName", required = false) String languageName,
            @RequestParam(value = "displayName", required = false) String displayName,
            @RequestParam(value = "defaultTrack", required = false, defaultValue = "false") boolean defaultTrack) {
        processingService.addSubtitleTrack(id, subtitleFile, languageCode, languageName, displayName, defaultTrack);
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.getMediaAssets(id));
    }

    @PatchMapping("/admin/content/{id}/subtitles/{subId}/default")
    public ResponseEntity<MediaAssetsResponse> setDefaultSubtitleTrack(
            @PathVariable String id,
            @PathVariable Long subId) {
        processingService.setDefaultSubtitleTrack(id, subId);
        return ResponseEntity.ok(adminService.getMediaAssets(id));
    }

    @DeleteMapping("/admin/content/{id}/subtitles/{subId}")
    public ResponseEntity<MediaAssetsResponse> removeSubtitleTrack(
            @PathVariable String id,
            @PathVariable Long subId) {
        processingService.removeSubtitleTrack(id, subId);
        return ResponseEntity.ok(adminService.getMediaAssets(id));
    }

    @PatchMapping("/admin/content/{id}/publish")
    public ResponseEntity<MediaResponse> togglePublish(@PathVariable String id) {
        return ResponseEntity.ok(adminService.togglePublish(id));
    }

    @DeleteMapping("/admin/content/{id}")
    public ResponseEntity<Void> deleteContent(@PathVariable String id) {
        adminService.deleteContent(id);
        return ResponseEntity.noContent().build();
    }

    // --- SERIES -> SEASONS -> EPISODES ADMIN ---

    @GetMapping("/admin/series/{seriesId}/seasons")
    public ResponseEntity<List<SeasonResponse>> getAdminSeasons(@PathVariable String seriesId) {
        return ResponseEntity.ok(adminService.getAdminSeasons(seriesId));
    }

    @PostMapping("/admin/series/{seriesId}/seasons")
    public ResponseEntity<SeasonResponse> createSeason(
            @PathVariable String seriesId,
            @Valid @RequestBody SeasonRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.createSeason(seriesId, request));
    }

    @PutMapping("/admin/seasons/{seasonId}")
    public ResponseEntity<SeasonResponse> updateSeason(
            @PathVariable Long seasonId,
            @RequestBody SeasonRequest request) {
        return ResponseEntity.ok(adminService.updateSeason(seasonId, request));
    }

    @DeleteMapping("/admin/seasons/{seasonId}")
    public ResponseEntity<Void> deleteSeason(@PathVariable Long seasonId) {
        adminService.deleteSeason(seasonId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/admin/seasons/{seasonId}/episodes")
    public ResponseEntity<List<EpisodeResponse>> getAdminEpisodes(@PathVariable Long seasonId) {
        return ResponseEntity.ok(adminService.getSeasonEpisodes(seasonId));
    }

    @PostMapping(value = "/admin/seasons/{seasonId}/episodes", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<EpisodeResponse> createEpisode(
            @PathVariable Long seasonId,
            @RequestParam(value = "episodeNumber", required = false) Integer episodeNumber,
            @RequestParam("title") String title,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "duration", required = false) String duration,
            @RequestParam(value = "originalLanguage", required = false, defaultValue = "English") String originalLanguage,
            @RequestParam(value = "published", required = false, defaultValue = "true") Boolean published,
            @RequestParam(value = "thumbnailFile", required = false) MultipartFile thumbnailFile,
            @RequestParam(value = "videoFile", required = false) MultipartFile videoFile) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.createEpisode(
                seasonId, episodeNumber, title, description, duration, originalLanguage, published, thumbnailFile, videoFile));
    }

    @GetMapping("/admin/episodes/{episodeId}")
    public ResponseEntity<EpisodeResponse> getAdminEpisode(@PathVariable Long episodeId) {
        return ResponseEntity.ok(adminService.getEpisodeDetailsForAdmin(episodeId));
    }

    @PutMapping("/admin/episodes/{episodeId}")
    public ResponseEntity<EpisodeResponse> updateEpisode(
            @PathVariable Long episodeId,
            @RequestBody EpisodeUpdateRequest request) {
        return ResponseEntity.ok(adminService.updateEpisode(episodeId, request));
    }

    @PatchMapping("/admin/episodes/{episodeId}/publish")
    public ResponseEntity<EpisodeResponse> toggleEpisodePublish(@PathVariable Long episodeId) {
        return ResponseEntity.ok(adminService.toggleEpisodePublish(episodeId));
    }

    @DeleteMapping("/admin/episodes/{episodeId}")
    public ResponseEntity<Void> deleteEpisode(@PathVariable Long episodeId) {
        adminService.deleteEpisode(episodeId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/admin/episodes/{episodeId}/audio", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<EpisodeResponse> addEpisodeAudio(
            @PathVariable Long episodeId,
            @RequestParam("file") MultipartFile audioFile,
            @RequestParam("languageCode") String languageCode,
            @RequestParam(value = "languageName", required = false) String languageName,
            @RequestParam(value = "trackName", required = false) String trackName,
            @RequestParam(value = "defaultTrack", required = false, defaultValue = "false") boolean defaultTrack,
            @RequestParam(value = "replace", required = false, defaultValue = "false") boolean replace) {
        processingService.addDubbedAudioTrack("ep-" + episodeId, audioFile, languageCode, languageName, trackName, defaultTrack, replace);
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.getEpisodeDetailsForAdmin(episodeId));
    }

    @DeleteMapping("/admin/episodes/{episodeId}/audio/{trackId}")
    public ResponseEntity<EpisodeResponse> removeEpisodeAudio(
            @PathVariable Long episodeId,
            @PathVariable Long trackId) {
        processingService.removeAudioTrack("ep-" + episodeId, trackId);
        return ResponseEntity.ok(adminService.getEpisodeDetailsForAdmin(episodeId));
    }

    @PostMapping(value = "/admin/episodes/{episodeId}/subtitles", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<EpisodeResponse> addEpisodeSubtitle(
            @PathVariable Long episodeId,
            @RequestParam("file") MultipartFile subtitleFile,
            @RequestParam("languageCode") String languageCode,
            @RequestParam(value = "languageName", required = false) String languageName,
            @RequestParam(value = "displayName", required = false) String displayName,
            @RequestParam(value = "defaultTrack", required = false, defaultValue = "false") boolean defaultTrack) {
        processingService.addSubtitleTrack("ep-" + episodeId, subtitleFile, languageCode, languageName, displayName, defaultTrack);
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.getEpisodeDetailsForAdmin(episodeId));
    }

    @DeleteMapping("/admin/episodes/{episodeId}/subtitles/{subId}")
    public ResponseEntity<EpisodeResponse> removeEpisodeSubtitle(
            @PathVariable Long episodeId,
            @PathVariable Long subId) {
        processingService.removeSubtitleTrack("ep-" + episodeId, subId);
        return ResponseEntity.ok(adminService.getEpisodeDetailsForAdmin(episodeId));
    }

    // --- LIVE TV ADMIN ---

    @GetMapping("/admin/live-tv/channels")
    public ResponseEntity<List<AdminLiveChannelResponse>> getAdminLiveChannels() {
        return ResponseEntity.ok(adminService.getAdminLiveChannels());
    }

    @PostMapping("/admin/live-tv/channels")
    public ResponseEntity<AdminLiveChannelResponse> createLiveChannel(@Valid @RequestBody LiveChannelRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.createLiveChannel(request));
    }

    @PutMapping("/admin/live-tv/channels/{id}")
    public ResponseEntity<AdminLiveChannelResponse> updateLiveChannel(
            @PathVariable Long id,
            @Valid @RequestBody LiveChannelRequest request) {
        return ResponseEntity.ok(adminService.updateLiveChannel(id, request));
    }

    @PostMapping(value = "/admin/live-tv/channels/{id}/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AdminLiveChannelResponse> uploadChannelLogo(
            @PathVariable Long id,
            @RequestParam("file") MultipartFile logoFile) {
        return ResponseEntity.ok(adminService.uploadChannelLogo(id, logoFile));
    }

    @DeleteMapping("/admin/live-tv/channels/{id}")
    public ResponseEntity<Void> deleteLiveChannel(@PathVariable Long id) {
        adminService.deleteLiveChannel(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/admin/live-tv/channels/{channelId}/programs")
    public ResponseEntity<LiveProgramResponse> createLiveProgram(
            @PathVariable Long channelId,
            @Valid @RequestBody LiveProgramRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.createLiveProgram(channelId, request));
    }

    @PutMapping("/admin/live-tv/programs/{programId}")
    public ResponseEntity<LiveProgramResponse> updateLiveProgram(
            @PathVariable Long programId,
            @Valid @RequestBody LiveProgramRequest request) {
        return ResponseEntity.ok(adminService.updateLiveProgram(programId, request));
    }

    @DeleteMapping("/admin/live-tv/programs/{programId}")
    public ResponseEntity<Void> deleteLiveProgram(@PathVariable Long programId) {
        adminService.deleteLiveProgram(programId);
        return ResponseEntity.noContent().build();
    }

    // --- SPORTS ADMIN ---

    @GetMapping("/admin/sports/matches")
    public ResponseEntity<List<AdminSportsMatchResponse>> getAdminSportsMatches() {
        return ResponseEntity.ok(adminService.getAdminSportsMatches());
    }

    @PostMapping("/admin/sports/tournaments")
    public ResponseEntity<SportsTournamentResponse> createTournament(@Valid @RequestBody SportsTournamentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.createTournament(request));
    }

    @DeleteMapping("/admin/sports/tournaments/{id}")
    public ResponseEntity<Void> deleteTournament(@PathVariable String id) {
        adminService.deleteTournament(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/admin/sports/teams")
    public ResponseEntity<SportsTeamResponse> createTeam(@Valid @RequestBody SportsTeamRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.createTeam(request));
    }

    @DeleteMapping("/admin/sports/teams/{id}")
    public ResponseEntity<Void> deleteTeam(@PathVariable String id) {
        adminService.deleteTeam(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/admin/sports/matches")
    public ResponseEntity<AdminSportsMatchResponse> createSportsMatch(@Valid @RequestBody SportsMatchRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.createSportsMatch(request));
    }

    @PutMapping("/admin/sports/matches/{id}")
    public ResponseEntity<AdminSportsMatchResponse> updateSportsMatch(
            @PathVariable String id,
            @Valid @RequestBody SportsMatchRequest request) {
        return ResponseEntity.ok(adminService.updateSportsMatch(id, request));
    }

    @DeleteMapping("/admin/sports/matches/{id}")
    public ResponseEntity<Void> deleteSportsMatch(@PathVariable String id) {
        adminService.deleteSportsMatch(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/admin/sports/matches/{id}/highlight", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AdminSportsMatchResponse> uploadMatchHighlight(
            @PathVariable String id,
            @RequestParam("file") MultipartFile videoFile) {
        return ResponseEntity.ok(adminService.uploadMatchHighlight(id, videoFile));
    }

    @PostMapping("/admin/sports/sync")
    public ResponseEntity<List<SportsEventResponse>> syncExternalSports() {
        return ResponseEntity.ok(adminService.syncExternalSports());
    }

    // --- GAMES ADMIN ---

    @GetMapping("/admin/games")
    public ResponseEntity<List<GameResponse>> getAdminGames() {
        return ResponseEntity.ok(adminService.getAdminGames());
    }

    @PostMapping("/admin/games")
    public ResponseEntity<GameResponse> createGame(@Valid @RequestBody GameRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.createGame(request));
    }

    @PutMapping("/admin/games/{id}")
    public ResponseEntity<GameResponse> updateGame(
            @PathVariable String id,
            @Valid @RequestBody GameRequest request) {
        return ResponseEntity.ok(adminService.updateGame(id, request));
    }

    @PostMapping(value = "/admin/games/{id}/thumbnail", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<GameResponse> uploadGameThumbnail(
            @PathVariable String id,
            @RequestParam("file") MultipartFile imageFile) {
        return ResponseEntity.ok(adminService.uploadGameThumbnail(id, imageFile));
    }

    @DeleteMapping("/admin/games/{id}")
    public ResponseEntity<Void> deleteGame(@PathVariable String id) {
        adminService.deleteGame(id);
        return ResponseEntity.noContent().build();
    }

    // --- USERS, ANALYTICS, PAYMENTS, SETTINGS ---

    @GetMapping("/admin/users")
    public ResponseEntity<List<UserResponse>> getUsers(@RequestParam(required = false) String q) {
        return ResponseEntity.ok(adminService.getUsers(q));
    }

    @PatchMapping("/admin/users/{id}/status")
    public ResponseEntity<UserResponse> toggleUserStatus(@PathVariable Long id) {
        return ResponseEntity.ok(adminService.toggleUserStatus(id));
    }

    @DeleteMapping("/admin/users/{id}")
    public ResponseEntity<Void> deleteUser(@PathVariable Long id) {
        adminService.deleteUser(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/admin/analytics")
    public ResponseEntity<AnalyticsResponse> getAnalytics(
            @RequestParam(required = false, defaultValue = "30 days") String range) {
        return ResponseEntity.ok(adminService.getAnalytics(range));
    }

    @GetMapping("/admin/payments")
    public ResponseEntity<List<AdminPaymentResponse>> getPayments(
            @RequestParam(required = false, defaultValue = "All") String status) {
        return ResponseEntity.ok(adminService.getPayments(status));
    }

    @PatchMapping("/admin/payments/{id}/refund")
    public ResponseEntity<AdminPaymentResponse> refundPayment(@PathVariable String id) {
        return ResponseEntity.ok(adminService.refundPayment(id));
    }

    @PostMapping("/admin/payments/{id}/refund")
    public ResponseEntity<RefundRecordResponse> issueRefund(
            @PathVariable String id,
            @RequestBody(required = false) IssueRefundRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return ResponseEntity.ok(paymentService.issueRefund(id, request, idempotencyKey));
    }

    @GetMapping("/admin/payments/{id}/refunds")
    public ResponseEntity<List<RefundRecordResponse>> getPaymentRefunds(@PathVariable String id) {
        return ResponseEntity.ok(paymentService.getRefundsForTransaction(SecurityUtils.requireUserId(), true, id));
    }

    @PostMapping("/admin/payments/refunds/{refundId}/verify")
    public ResponseEntity<RefundRecordResponse> verifyRefundStatus(@PathVariable String refundId) {
        return ResponseEntity.ok(paymentService.verifyRefundStatus(refundId));
    }

    @PostMapping("/admin/payments/reconcile")
    public ResponseEntity<ReconciliationSummaryResponse> reconcilePayments() {
        return ResponseEntity.ok(reconciliationService.reconcileAllPending());
    }

    @GetMapping("/admin/payments/webhooks")
    public ResponseEntity<List<WebhookEventLogResponse>> getWebhookLogs() {
        return ResponseEntity.ok(paymentService.getRecentWebhookLogs());
    }

    @GetMapping("/admin/settings")
    public ResponseEntity<PlatformSettingsResponse> getSettings() {
        return ResponseEntity.ok(adminService.getSettings());
    }

    @PutMapping("/admin/settings")
    public ResponseEntity<PlatformSettingsResponse> updateSettings(
            @RequestBody UpdatePlatformSettingsRequest request) {
        return ResponseEntity.ok(adminService.updateSettings(request));
    }
}
