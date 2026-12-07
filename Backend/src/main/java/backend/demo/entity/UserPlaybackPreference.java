package backend.demo.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "user_playback_preferences")
public class UserPlaybackPreference {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private UserAccount user;

    @Column(name = "preferred_audio_language", length = 16)
    private String preferredAudioLanguage;

    @Column(name = "preferred_subtitle_language", length = 16)
    private String preferredSubtitleLanguage;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public UserAccount getUser() {
        return user;
    }

    public void setUser(UserAccount user) {
        this.user = user;
    }

    public String getPreferredAudioLanguage() {
        return preferredAudioLanguage;
    }

    public void setPreferredAudioLanguage(String preferredAudioLanguage) {
        this.preferredAudioLanguage = preferredAudioLanguage;
    }

    public String getPreferredSubtitleLanguage() {
        return preferredSubtitleLanguage;
    }

    public void setPreferredSubtitleLanguage(String preferredSubtitleLanguage) {
        this.preferredSubtitleLanguage = preferredSubtitleLanguage;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
