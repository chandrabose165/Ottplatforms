package backend.demo.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(
    name = "audio_tracks",
    indexes = {
        @Index(name = "idx_audio_track_media", columnList = "media_id"),
        @Index(name = "idx_audio_track_media_lang", columnList = "media_id,language_code")
    }
)
public class AudioTrack {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "media_id", nullable = false, length = 80)
    private String mediaId;

    @Column(name = "language_code", nullable = false, length = 16)
    private String languageCode;

    @Column(name = "language_name", nullable = false, length = 60)
    private String languageName;

    @Column(nullable = false, length = 100)
    private String trackName;

    @Column(length = 500)
    private String filePath;

    @Column(length = 500)
    private String playlistPath;

    @Column(length = 40)
    private String codec = "aac";

    @Column(length = 30)
    private String channels = "2.0";

    @Column
    private Integer sourceStreamIndex;

    @Column(nullable = false)
    private boolean originalTrack = false;

    @Column(nullable = false)
    private boolean defaultTrack = false;

    @Column(nullable = false, length = 30)
    private String status = "UPLOADED";

    @Column(name = "is_active", nullable = false, columnDefinition = "boolean default true")
    private boolean active = true;

    @Column
    private Integer durationSeconds;

    @Column(length = 500)
    private String errorMessage;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @Column
    private Instant updatedAt = Instant.now();

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getMediaId() {
        return mediaId;
    }

    public void setMediaId(String mediaId) {
        this.mediaId = mediaId;
    }

    public String getLanguageCode() {
        return languageCode;
    }

    public void setLanguageCode(String languageCode) {
        this.languageCode = languageCode;
    }

    public String getLanguageName() {
        return languageName;
    }

    public void setLanguageName(String languageName) {
        this.languageName = languageName;
    }

    public String getTrackName() {
        return trackName;
    }

    public void setTrackName(String trackName) {
        this.trackName = trackName;
    }

    public String getFilePath() {
        return filePath;
    }

    public void setFilePath(String filePath) {
        this.filePath = filePath;
    }

    public String getPlaylistPath() {
        return playlistPath;
    }

    public void setPlaylistPath(String playlistPath) {
        this.playlistPath = playlistPath;
    }

    public String getCodec() {
        return codec;
    }

    public void setCodec(String codec) {
        this.codec = codec;
    }

    public String getChannels() {
        return channels;
    }

    public void setChannels(String channels) {
        this.channels = channels;
    }

    public Integer getSourceStreamIndex() {
        return sourceStreamIndex;
    }

    public void setSourceStreamIndex(Integer sourceStreamIndex) {
        this.sourceStreamIndex = sourceStreamIndex;
    }

    public boolean isOriginalTrack() {
        return originalTrack;
    }

    public void setOriginalTrack(boolean originalTrack) {
        this.originalTrack = originalTrack;
    }

    public boolean isDefaultTrack() {
        return defaultTrack;
    }

    public void setDefaultTrack(boolean defaultTrack) {
        this.defaultTrack = defaultTrack;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
        this.updatedAt = Instant.now();
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
        this.updatedAt = Instant.now();
    }

    public Integer getDurationSeconds() {
        return durationSeconds;
    }

    public void setDurationSeconds(Integer durationSeconds) {
        this.durationSeconds = durationSeconds;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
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

    public boolean isReadyForPlayback() {
        return active && ("READY".equalsIgnoreCase(status) || "COMPLETED".equalsIgnoreCase(status))
                && playlistPath != null && !playlistPath.isBlank();
    }
}
