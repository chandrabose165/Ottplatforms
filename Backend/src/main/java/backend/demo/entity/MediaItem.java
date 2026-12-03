package backend.demo.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "media_items")
public class MediaItem {

    @Id
    @Column(length = 80)
    private String id;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(length = 200)
    private String subtitle;

    @Column(length = 1000)
    private String description;

    @Column(nullable = false, length = 50)
    private String genre;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "media_languages", joinColumns = @JoinColumn(name = "media_id"))
    @OrderColumn(name = "lang_order")
    @Column(name = "language_name", nullable = false, length = 40)
    private List<String> languages = new ArrayList<>();

    @Column(name = "release_year", nullable = false)
    private Integer year;

    @Column(nullable = false, length = 10)
    private String rating;

    @Column(length = 30)
    private String imdb;

    @Column(name = "media_type", nullable = false, length = 20)
    private String type;

    @Column(nullable = false, length = 30)
    private String duration;

    @Column(nullable = false)
    private Integer progress = 0;

    @Column(length = 500)
    private String image;

    @Column(length = 200)
    private String featuredImage;

    @Column(length = 100)
    private String badge;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "media_tags", joinColumns = @JoinColumn(name = "media_id"))
    @OrderColumn(name = "tag_order")
    @Column(name = "tag_name", nullable = false, length = 50)
    private List<String> tags = new ArrayList<>();

    @Column(nullable = false)
    private boolean featured = false;

    @Column
    private Integer featuredOrder;

    @Column(nullable = false)
    private boolean inCatalog = true;

    @Column(nullable = false)
    private boolean published = true;

    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean kidsFriendly = false;

    @Column
    private Integer seasons;

    @Column
    private Integer episodes;

    @Column(length = 30)
    private String seriesStatus;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @Column
    private Instant updatedAt = Instant.now();

    @Column(length = 60)
    private String originalLanguage;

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

    @Column
    private Integer durationSeconds;

    @Column(length = 30)
    private String processingStatus = "READY";

    @Column
    private Integer processingProgress = 100;

    @Column(length = 1000)
    private String processingError;

    @Column(length = 500)
    private String masterPlaylistPath;

    @Column(length = 500)
    private String backdropUrl;

    @Column(length = 500)
    private String trailerUrl;

    @Column(length = 500)
    private String thumbnailUrl;

    @Column(length = 80)
    private String country;

    @Column(length = 20)
    private String ageRating = "UA 13+";

    @Column(length = 40)
    private String contentCategory;

    @Column(length = 30)
    private String targetAgeGroup;

    @Column(nullable = false, length = 20, columnDefinition = "varchar(20) default 'FREE'")
    private String accessTier = "FREE";

    @Column
    private Integer purchasePrice;

    @Column
    private Integer rentalPrice;

    @Column
    private Integer rentalHours = 48;

    @Column(name = "publish_at")
    private Instant publishAt;

    @Column(name = "available_until")
    private Instant availableUntil;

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

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getSubtitle() {
        return subtitle;
    }

    public void setSubtitle(String subtitle) {
        this.subtitle = subtitle;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getGenre() {
        return genre;
    }

    public void setGenre(String genre) {
        this.genre = genre;
    }

    public List<String> getLanguages() {
        return languages;
    }

    public void setLanguages(List<String> languages) {
        this.languages = languages != null ? new ArrayList<>(languages) : new ArrayList<>();
    }

    public Integer getYear() {
        return year;
    }

    public void setYear(Integer year) {
        this.year = year;
    }

    public String getRating() {
        return rating;
    }

    public void setRating(String rating) {
        this.rating = rating;
    }

    public String getImdb() {
        return imdb;
    }

    public void setImdb(String imdb) {
        this.imdb = imdb;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getDuration() {
        return duration;
    }

    public void setDuration(String duration) {
        this.duration = duration;
    }

    public Integer getProgress() {
        return progress;
    }

    public void setProgress(Integer progress) {
        this.progress = progress;
    }

    public String getImage() {
        return image;
    }

    public void setImage(String image) {
        this.image = image;
    }

    public String getFeaturedImage() {
        return featuredImage;
    }

    public void setFeaturedImage(String featuredImage) {
        this.featuredImage = featuredImage;
    }

    public String getBadge() {
        return badge;
    }

    public void setBadge(String badge) {
        this.badge = badge;
    }

    public List<String> getTags() {
        return tags;
    }

    public void setTags(List<String> tags) {
        this.tags = tags != null ? new ArrayList<>(tags) : new ArrayList<>();
    }

    public boolean isFeatured() {
        return featured;
    }

    public void setFeatured(boolean featured) {
        this.featured = featured;
    }

    public Integer getFeaturedOrder() {
        return featuredOrder;
    }

    public void setFeaturedOrder(Integer featuredOrder) {
        this.featuredOrder = featuredOrder;
    }

    public boolean isInCatalog() {
        return inCatalog;
    }

    public void setInCatalog(boolean inCatalog) {
        this.inCatalog = inCatalog;
    }

    public boolean isPublished() {
        return published;
    }

    public void setPublished(boolean published) {
        this.published = published;
    }

    public Instant getPublishAt() {
        return publishAt;
    }

    public void setPublishAt(Instant publishAt) {
        this.publishAt = publishAt;
    }

    public Instant getAvailableUntil() {
        return availableUntil;
    }

    public void setAvailableUntil(Instant availableUntil) {
        this.availableUntil = availableUntil;
    }

    /**
     * Returns true when this title is published, its scheduled publish time (if any) has arrived,
     * and its availability ending time (if any) has not yet passed.
     */
    public boolean isAvailableToUsers() {
        return isAvailableToUsersAt(Instant.now());
    }

    public boolean isAvailableToUsersAt(Instant now) {
        if (!published) {
            return false;
        }
        if (publishAt != null && publishAt.isAfter(now)) {
            return false;
        }
        return availableUntil == null || availableUntil.isAfter(now);
    }

    public boolean isKidsFriendly() {
        return kidsFriendly;
    }

    public void setKidsFriendly(boolean kidsFriendly) {
        this.kidsFriendly = kidsFriendly;
    }

    public Integer getSeasons() {
        return seasons;
    }

    public void setSeasons(Integer seasons) {
        this.seasons = seasons;
    }

    public Integer getEpisodes() {
        return episodes;
    }

    public void setEpisodes(Integer episodes) {
        this.episodes = episodes;
    }

    public String getSeriesStatus() {
        return seriesStatus;
    }

    public void setSeriesStatus(String seriesStatus) {
        this.seriesStatus = seriesStatus;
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

    public Integer getDurationSeconds() {
        return durationSeconds;
    }

    public void setDurationSeconds(Integer durationSeconds) {
        this.durationSeconds = durationSeconds;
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

    public String getBackdropUrl() {
        return backdropUrl;
    }

    public void setBackdropUrl(String backdropUrl) {
        this.backdropUrl = backdropUrl;
    }

    public String getTrailerUrl() {
        return trailerUrl;
    }

    public void setTrailerUrl(String trailerUrl) {
        this.trailerUrl = trailerUrl;
    }

    public String getThumbnailUrl() {
        return thumbnailUrl;
    }

    public void setThumbnailUrl(String thumbnailUrl) {
        this.thumbnailUrl = thumbnailUrl;
    }

    public String getCountry() {
        return country;
    }

    public void setCountry(String country) {
        this.country = country;
    }

    public String getAgeRating() {
        return ageRating;
    }

    public void setAgeRating(String ageRating) {
        this.ageRating = ageRating;
    }

    public String getContentCategory() {
        return contentCategory;
    }

    public void setContentCategory(String contentCategory) {
        this.contentCategory = contentCategory;
    }

    public String getTargetAgeGroup() {
        return targetAgeGroup;
    }

    public void setTargetAgeGroup(String targetAgeGroup) {
        this.targetAgeGroup = targetAgeGroup;
    }

    public String getAccessTier() {
        return accessTier;
    }

    public void setAccessTier(String accessTier) {
        this.accessTier = accessTier;
    }

    public Integer getPurchasePrice() {
        return purchasePrice;
    }

    public void setPurchasePrice(Integer purchasePrice) {
        this.purchasePrice = purchasePrice;
    }

    public Integer getRentalPrice() {
        return rentalPrice;
    }

    public void setRentalPrice(Integer rentalPrice) {
        this.rentalPrice = rentalPrice;
    }

    public Integer getRentalHours() {
        return rentalHours;
    }

    public void setRentalHours(Integer rentalHours) {
        this.rentalHours = rentalHours;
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
