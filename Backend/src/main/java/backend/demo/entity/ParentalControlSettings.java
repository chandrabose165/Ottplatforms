package backend.demo.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "parental_controls")
public class ParentalControlSettings {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    @Column(nullable = false)
    private boolean pinEnabled = false;

    @Column(length = 10)
    private String pinCode = "1234";

    @Column(nullable = false, length = 20)
    private String maxAgeRating = "UA 16+";

    @Column(nullable = false)
    private boolean kidsModeLocked = false;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "parental_restricted_genres", joinColumns = @JoinColumn(name = "parental_id"))
    @Column(name = "genre_name", nullable = false, length = 40)
    private List<String> restrictedGenres = new ArrayList<>();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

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

    public boolean isPinEnabled() {
        return pinEnabled;
    }

    public void setPinEnabled(boolean pinEnabled) {
        this.pinEnabled = pinEnabled;
    }

    public String getPinCode() {
        return pinCode;
    }

    public void setPinCode(String pinCode) {
        this.pinCode = pinCode;
    }

    public String getMaxAgeRating() {
        return maxAgeRating;
    }

    public void setMaxAgeRating(String maxAgeRating) {
        this.maxAgeRating = maxAgeRating;
    }

    public boolean isKidsModeLocked() {
        return kidsModeLocked;
    }

    public void setKidsModeLocked(boolean kidsModeLocked) {
        this.kidsModeLocked = kidsModeLocked;
    }

    public List<String> getRestrictedGenres() {
        return restrictedGenres;
    }

    public void setRestrictedGenres(List<String> restrictedGenres) {
        this.restrictedGenres = restrictedGenres != null ? new ArrayList<>(restrictedGenres) : new ArrayList<>();
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
