package backend.demo.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(
    name = "episodes",
    indexes = {
        @Index(name = "idx_episodes_season", columnList = "season_id"),
        @Index(name = "idx_episodes_series", columnList = "series_id")
    },
    uniqueConstraints = @UniqueConstraint(columnNames = {"season_id", "episode_number"})
)
public class Episode {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "season_id", nullable = false)
    private Long seasonId;

    @Column(name = "series_id", nullable = false, length = 80)
    private String seriesId;

    @Column(name = "episode_number", nullable = false)
    private Integer episodeNumber;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(length = 1000)
    private String description;

    @Column(length = 30)
    private String duration = "45 min";

    @Column
    private Integer durationSeconds;

    @Column(length = 500)
    private String thumbnailUrl;

    @Column(length = 60)
    private String originalLanguage = "English";

    @Column(length = 500)
    private String sourceFilePath;

    @Column(length = 255)
    private String originalFilename;

    @Column
    private Long sourceFileSize;

    @Column
    private Integer sourceWidth;

    @Column
    private Integer sourceHeight;

    @Column(length = 40)
    private String originalResolution;

    @Column(length = 60)
    private String videoCodec;

    @Column(length = 60)
    private String audioCodec;

    @Column
    private Long videoBitrate;

    @Column(length = 30)
    private String frameRate;

    @Column(length = 30)
    private String processingStatus = "READY";

    @Column
    private Integer processingProgress = 100;

    @Column(length = 1000)
    private String processingError;

    @Column(length = 500)
    private String masterPlaylistPath;

    @Column(nullable = false)
    private boolean published = true;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @Column
    private Instant updatedAt = Instant.now();

    @Column(name = "intro_start_seconds")
    private Integer introStartSeconds;

    @Column(name = "intro_end_seconds")
    private Integer introEndSeconds;

    @Column(name = "recap_start_seconds")
    private Integer recapStartSeconds;

    @Column(name = "recap_end_seconds")
    private Integer recapEndSeconds;

    @Column(name = "credits_start_seconds")
    private Integer creditsStartSeconds;

    public String mediaAssetKey() {
        return "ep-" + id;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getSeasonId() {
        return seasonId;
    }

    public void setSeasonId(Long seasonId) {
        this.seasonId = seasonId;
    }

    public String getSeriesId() {
        return seriesId;
    }

    public void setSeriesId(String seriesId) {
        this.seriesId = seriesId;
    }

    public Integer getEpisodeNumber() {
        return episodeNumber;
    }

    public void setEpisodeNumber(Integer episodeNumber) {
        this.episodeNumber = episodeNumber;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getDuration() {
        return duration;
    }

    public void setDuration(String duration) {
        this.duration = duration;
    }

    public Integer getDurationSeconds() {
        return durationSeconds;
    }

    public void setDurationSeconds(Integer durationSeconds) {
        this.durationSeconds = durationSeconds;
    }

    public String getThumbnailUrl() {
        return thumbnailUrl;
    }

    public void setThumbnailUrl(String thumbnailUrl) {
        this.thumbnailUrl = thumbnailUrl;
    }

    public String getOriginalLanguage() {
        return originalLanguage;
    }

    public void setOriginalLanguage(String originalLanguage) {
        this.originalLanguage = originalLanguage;
    }

    public String getSourceFilePath() {
        return sourceFilePath;
    }

    public void setSourceFilePath(String sourceFilePath) {
        this.sourceFilePath = sourceFilePath;
    }

    public String getOriginalFilename() {
        return originalFilename;
    }

    public void setOriginalFilename(String originalFilename) {
        this.originalFilename = originalFilename;
    }

    public Long getSourceFileSize() {
        return sourceFileSize;
    }

    public void setSourceFileSize(Long sourceFileSize) {
        this.sourceFileSize = sourceFileSize;
    }

    public Integer getSourceWidth() {
        return sourceWidth;
    }

    public void setSourceWidth(Integer sourceWidth) {
        this.sourceWidth = sourceWidth;
    }

    public Integer getSourceHeight() {
        return sourceHeight;
    }

    public void setSourceHeight(Integer sourceHeight) {
        this.sourceHeight = sourceHeight;
    }

    public String getOriginalResolution() {
        return originalResolution;
    }

    public void setOriginalResolution(String originalResolution) {
        this.originalResolution = originalResolution;
    }

    public String getVideoCodec() {
        return videoCodec;
    }

    public void setVideoCodec(String videoCodec) {
        this.videoCodec = videoCodec;
    }

    public String getAudioCodec() {
        return audioCodec;
    }

    public void setAudioCodec(String audioCodec) {
        this.audioCodec = audioCodec;
    }

    public Long getVideoBitrate() {
        return videoBitrate;
    }

    public void setVideoBitrate(Long videoBitrate) {
        this.videoBitrate = videoBitrate;
    }

    public String getFrameRate() {
        return frameRate;
    }

    public void setFrameRate(String frameRate) {
        this.frameRate = frameRate;
    }

    public String getProcessingStatus() {
        return processingStatus;
    }

    public void setProcessingStatus(String processingStatus) {
        this.processingStatus = processingStatus;
    }

    public Integer getProcessingProgress() {
        return processingProgress;
    }

    public void setProcessingProgress(Integer processingProgress) {
        this.processingProgress = processingProgress;
    }

    public String getProcessingError() {
        return processingError;
    }

    public void setProcessingError(String processingError) {
        this.processingError = processingError;
    }

    public String getMasterPlaylistPath() {
        return masterPlaylistPath;
    }

    public void setMasterPlaylistPath(String masterPlaylistPath) {
        this.masterPlaylistPath = masterPlaylistPath;
    }

    public boolean isPublished() {
        return published;
    }

    public void setPublished(boolean published) {
        this.published = published;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public Integer getIntroStartSeconds() {
        return introStartSeconds;
    }

    public void setIntroStartSeconds(Integer introStartSeconds) {
        this.introStartSeconds = introStartSeconds;
    }

    public Integer getIntroEndSeconds() {
        return introEndSeconds;
    }

    public void setIntroEndSeconds(Integer introEndSeconds) {
        this.introEndSeconds = introEndSeconds;
    }

    public Integer getRecapStartSeconds() {
        return recapStartSeconds;
    }

    public void setRecapStartSeconds(Integer recapStartSeconds) {
        this.recapStartSeconds = recapStartSeconds;
    }

    public Integer getRecapEndSeconds() {
        return recapEndSeconds;
    }

    public void setRecapEndSeconds(Integer recapEndSeconds) {
        this.recapEndSeconds = recapEndSeconds;
    }

    public Integer getCreditsStartSeconds() {
        return creditsStartSeconds;
    }

    public void setCreditsStartSeconds(Integer creditsStartSeconds) {
        this.creditsStartSeconds = creditsStartSeconds;
    }
}
