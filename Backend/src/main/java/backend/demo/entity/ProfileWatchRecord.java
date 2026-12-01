package backend.demo.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(
    name = "profile_watch_records",
    uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "profile_id", "media_id"})
)
public class ProfileWatchRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "profile_id", nullable = false, length = 60)
    private String profileId;

    @Column(name = "media_id", nullable = false, length = 80)
    private String mediaId;

    @Column(nullable = false)
    private int watchCount = 0;

    @Column(nullable = false)
    private int progress = 0;

    @Column(nullable = false)
    private int elapsedSeconds = 0;

    @Column(length = 20)
    private String quality = "1080p";

    @Column(length = 40)
    private String audioLanguage = "English";

    @Column(length = 40)
    private String subtitles = "English";

    @Column(nullable = false)
    private Instant lastWatchedAt = Instant.now();

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getProfileId() {
        return profileId;
    }

    public void setProfileId(String profileId) {
        this.profileId = profileId;
    }

    public String getMediaId() {
        return mediaId;
    }

    public void setMediaId(String mediaId) {
        this.mediaId = mediaId;
    }

    public int getWatchCount() {
        return watchCount;
    }

    public void setWatchCount(int watchCount) {
        this.watchCount = watchCount;
    }

    public int getProgress() {
        return progress;
    }

    public void setProgress(int progress) {
        this.progress = progress;
    }

    public int getElapsedSeconds() {
        return elapsedSeconds;
    }

    public void setElapsedSeconds(int elapsedSeconds) {
        this.elapsedSeconds = elapsedSeconds;
    }

    public String getQuality() {
        return quality;
    }

    public void setQuality(String quality) {
        this.quality = quality;
    }

    public String getAudioLanguage() {
        return audioLanguage;
    }

    public void setAudioLanguage(String audioLanguage) {
        this.audioLanguage = audioLanguage;
    }

    public String getSubtitles() {
        return subtitles;
    }

    public void setSubtitles(String subtitles) {
        this.subtitles = subtitles;
    }

    public Instant getLastWatchedAt() {
        return lastWatchedAt;
    }

    public void setLastWatchedAt(Instant lastWatchedAt) {
        this.lastWatchedAt = lastWatchedAt;
    }
}
