package backend.demo.service;

import backend.demo.dto.DtoMapper;
import backend.demo.dto.FeatureDtos.*;
import backend.demo.entity.*;
import backend.demo.exception.ApiException;
import backend.demo.repository.*;
import java.time.Instant;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserFeaturesService {

    private static final List<SupportPageResponse> SUPPORT_PAGES = List.of(
        new SupportPageResponse(
            "privacy-policy",
            "Privacy Policy",
            "How Cineflick collects, uses, and protects your viewing and account information.",
            List.of(
                "We store only the profile, watchlist, playback progress, and subscription metadata needed to personalize your experience.",
                "Your password is encrypted with BCrypt and never exposed in API responses.",
                "You can update preferences, parental controls, or request account deletion anytime."
            )),
        new SupportPageResponse(
            "terms-of-service",
            "Terms of Service",
            "Rules and guidelines for streaming movies, series, live TV, and games on Cineflick.",
            List.of(
                "Free accounts include 1-minute previews; active subscriptions unlock unlimited HD/4K streaming.",
                "Plans renew monthly and may be upgraded or cancelled at any time.",
                "Content availability may vary by region and audio language selection."
            )),
        new SupportPageResponse(
            "help-centre",
            "Help Centre",
            "Quick answers for playback, downloads, billing, and profile management.",
            List.of(
                "Use the Profile Switcher to switch between Personal, Kids, or custom profiles.",
                "Enable Parental Controls from your avatar menu to set a PIN and restrict mature titles.",
                "Contact support anytime through the Help & Support form."
            )),
        new SupportPageResponse(
            "contact-us",
            "Contact Us",
            "Reach the Cineflick support team for billing, playback, or technical questions.",
            List.of(
                "Support email: support@cineflick.com",
                "Typical response time: under 24 hours",
                "Submit a ticket directly using the contact form."
            ))
    );

    private static final List<FaqItemResponse> FAQ_ITEMS = List.of(
        new FaqItemResponse("faq-1", "How does the 1-minute preview work?",
            "Signed-in users on the Free tier can watch a 60-second preview of any title before choosing a monthly plan."),
        new FaqItemResponse("faq-2", "How do I manage Parental Controls?",
            "Open your profile menu in the top bar and select Parental Controls to set a 4-digit PIN and age rating limit."),
        new FaqItemResponse("faq-3", "Can I download movies to watch offline?",
            "Yes. Open any title modal and click the Download button, then manage saved titles from Downloads in your profile menu."),
        new FaqItemResponse("faq-4", "How many profiles can I create?",
            "Every account comes with Personal and Kids profiles plus unlimited custom avatar profiles.")
    );

    private final UserNotificationRepository notificationRepo;
    private final ProfileWatchRecordRepository watchRepo;
    private final UserDownloadRepository downloadRepo;
    private final ParentalControlRepository parentalRepo;
    private final SupportTicketRepository ticketRepo;
    private final MediaItemRepository mediaRepo;
    private final UserAccountRepository userRepo;
    private final PaymentService paymentService;

    public UserFeaturesService(
            UserNotificationRepository notificationRepo,
            ProfileWatchRecordRepository watchRepo,
            UserDownloadRepository downloadRepo,
            ParentalControlRepository parentalRepo,
            SupportTicketRepository ticketRepo,
            MediaItemRepository mediaRepo,
            UserAccountRepository userRepo,
            PaymentService paymentService) {
        this.notificationRepo = notificationRepo;
        this.watchRepo = watchRepo;
        this.downloadRepo = downloadRepo;
        this.parentalRepo = parentalRepo;
        this.ticketRepo = ticketRepo;
        this.mediaRepo = mediaRepo;
        this.userRepo = userRepo;
        this.paymentService = paymentService;
    }

    public NotificationsSummaryResponse getNotifications(Long userId) {
        List<NotificationResponse> items = notificationRepo.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(n -> new NotificationResponse(n.getId(), n.getTitle(), n.getMessage(), n.getType(), n.isRead(), n.getCreatedAt()))
                .toList();
        long unread = notificationRepo.countByUserIdAndReadFalse(userId);
        return new NotificationsSummaryResponse(unread, items);
    }

    @Transactional
    public NotificationsSummaryResponse markNotificationRead(Long userId, Long notificationId) {
        UserNotification n = notificationRepo.findById(notificationId)
                .filter(item -> item.getUserId().equals(userId))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Notification not found"));
        n.setRead(true);
        notificationRepo.save(n);
        return getNotifications(userId);
    }

    @Transactional
    public NotificationsSummaryResponse markAllNotificationsRead(Long userId) {
        List<UserNotification> items = notificationRepo.findByUserIdOrderByCreatedAtDesc(userId);
        items.forEach(item -> item.setRead(true));
        notificationRepo.saveAll(items);
        return getNotifications(userId);
    }

    public List<WatchHistoryItemResponse> getWatchHistory(Long userId, String profileId) {
        String resolvedProfile = (profileId != null && !profileId.isBlank()) ? profileId.trim() : "Person";
        return watchRepo.findByUserIdAndProfileIdOrderByWatchCountDesc(userId, resolvedProfile).stream()
                .sorted(Comparator.comparing(ProfileWatchRecord::getLastWatchedAt).reversed())
                .map(rec -> mediaRepo.findById(rec.getMediaId())
                        .filter(MediaItem::isAvailableToUsers)
                        .map(media -> new WatchHistoryItemResponse(
                                DtoMapper.toMediaResponse(media, rec.getProgress(), false),
                                rec.getWatchCount(),
                                rec.getProgress(),
                                rec.getElapsedSeconds(),
                                rec.getLastWatchedAt()))
                        .orElse(null))
                .filter(Objects::nonNull)
                .toList();
    }

    @Transactional
    public void removeHistoryItem(Long userId, String profileId, String mediaId) {
        String resolvedProfile = (profileId != null && !profileId.isBlank()) ? profileId.trim() : "Person";
        watchRepo.findByUserIdAndProfileIdAndMediaId(userId, resolvedProfile, mediaId)
                .ifPresent(watchRepo::delete);
    }

    @Transactional
    public void clearWatchHistory(Long userId, String profileId) {
        String resolvedProfile = (profileId != null && !profileId.isBlank()) ? profileId.trim() : "Person";
        List<ProfileWatchRecord> records = watchRepo.findByUserIdAndProfileIdOrderByWatchCountDesc(userId, resolvedProfile);
        watchRepo.deleteAll(records);
    }

    public List<DownloadItemResponse> getDownloads(Long userId) {
        return downloadRepo.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(d -> new DownloadItemResponse(
                        d.getId(),
                        d.getMediaId(),
                        mediaRepo.findById(d.getMediaId()).map(DtoMapper::toMediaResponse).orElse(null),
                        d.getQuality(),
                        d.getStatus(),
                        d.getSizeLabel(),
                        d.getCreatedAt()))
                .toList();
    }

    @Transactional
    public DownloadItemResponse addDownload(Long userId, String mediaId, DownloadRequest request) {
        MediaItem media = mediaRepo.findById(mediaId)
                .filter(MediaItem::isAvailableToUsers)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Media title not found"));
        boolean isAdmin = userRepo.findById(userId)
                .map(u -> "ADMIN".equalsIgnoreCase(u.getRole()))
                .orElse(false);
        if (!paymentService.hasMediaAccess(userId, media, isAdmin)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Active subscription or purchase required to download this premium title");
        }

        String quality = (request != null && request.quality() != null && !request.quality().isBlank())
                ? request.quality().trim()
                : "1080p";

        UserDownload download = downloadRepo.findByUserIdAndMediaId(userId, mediaId).orElseGet(UserDownload::new);
        download.setUserId(userId);
        download.setMediaId(mediaId);
        download.setQuality(quality);
        download.setStatus("Completed");
        download.setSizeLabel("4K".equalsIgnoreCase(quality) ? "3.2 GB" : "1.4 GB");
        download = downloadRepo.save(download);

        return new DownloadItemResponse(
                download.getId(),
                download.getMediaId(),
                DtoMapper.toMediaResponse(media),
                download.getQuality(),
                download.getStatus(),
                download.getSizeLabel(),
                download.getCreatedAt()
        );
    }

    @Transactional
    public void removeDownload(Long userId, String mediaId) {
        downloadRepo.deleteByUserIdAndMediaId(userId, mediaId);
    }

    public ParentalControlResponse getParentalControls(Long userId) {
        ParentalControlSettings settings = parentalRepo.findByUserId(userId)
                .orElseGet(() -> {
                    ParentalControlSettings s = new ParentalControlSettings();
                    s.setUserId(userId);
                    return s;
                });
        return toParentalResponse(settings);
    }

    @Transactional
    public ParentalControlResponse updateParentalControls(Long userId, UpdateParentalControlRequest request) {
        ParentalControlSettings settings = parentalRepo.findByUserId(userId)
                .orElseGet(() -> {
                    ParentalControlSettings s = new ParentalControlSettings();
                    s.setUserId(userId);
                    return s;
                });
        if (settings.isPinEnabled()) {
            String supplied = request.currentPin() != null ? request.currentPin().trim() : "";
            String expected = settings.getPinCode() != null ? settings.getPinCode() : "1234";
            if (!expected.equals(supplied)) {
                throw new ApiException(HttpStatus.FORBIDDEN, "Valid current parental PIN is required to modify locked controls");
            }
        }
        if (request.pinEnabled() != null) settings.setPinEnabled(request.pinEnabled());
        if (request.pinCode() != null && !request.pinCode().isBlank()) settings.setPinCode(request.pinCode().trim());
        if (request.maxAgeRating() != null && !request.maxAgeRating().isBlank()) {
            settings.setMaxAgeRating(request.maxAgeRating().trim());
        }
        if (request.kidsModeLocked() != null) settings.setKidsModeLocked(request.kidsModeLocked());
        if (request.restrictedGenres() != null) settings.setRestrictedGenres(request.restrictedGenres());
        settings.setUpdatedAt(Instant.now());
        settings = parentalRepo.save(settings);
        return toParentalResponse(settings);
    }

    public Map<String, Boolean> verifyParentalPin(Long userId, VerifyPinRequest request) {
        ParentalControlSettings settings = parentalRepo.findByUserId(userId).orElse(null);
        String expected = (settings != null && settings.getPinCode() != null) ? settings.getPinCode() : "1234";
        return Map.of("valid", expected.equals(request.pin().trim()));
    }

    public List<SupportPageResponse> getSupportPages() {
        return SUPPORT_PAGES;
    }

    public SupportPageResponse getSupportPageBySlug(String slug) {
        return SUPPORT_PAGES.stream()
                .filter(p -> p.slug().equalsIgnoreCase(slug.trim()))
                .findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Support page not found"));
    }

    public List<FaqItemResponse> getFaqItems() {
        return FAQ_ITEMS;
    }

    public List<SupportTicketResponse> getUserTickets(Long userId) {
        return ticketRepo.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toTicketResponse)
                .toList();
    }

    @Transactional
    public SupportTicketResponse createSupportTicket(Long userId, SupportTicketRequest request) {
        UserAccount user = userId != null ? userRepo.findById(userId).orElse(null) : null;
        String email = (request.email() != null && !request.email().isBlank())
                ? request.email().trim()
                : (user != null ? user.getEmail() : "guest@cineflick.com");
        String name = (request.name() != null && !request.name().isBlank())
                ? request.name().trim()
                : (user != null ? user.getName() : "Guest Viewer");

        SupportTicket ticket = new SupportTicket();
        ticket.setUserId(userId);
        ticket.setName(name);
        ticket.setEmail(email);
        ticket.setCategory(request.category() != null && !request.category().isBlank()
                ? request.category().trim()
                : "General");
        ticket.setSubject(request.subject().trim());
        ticket.setMessage(request.message().trim());
        ticket.setStatus("Open");
        ticket = ticketRepo.save(ticket);
        return toTicketResponse(ticket);
    }

    private ParentalControlResponse toParentalResponse(ParentalControlSettings s) {
        return new ParentalControlResponse(
                s.isPinEnabled(),
                s.getMaxAgeRating(),
                s.isKidsModeLocked(),
                List.copyOf(s.getRestrictedGenres())
        );
    }

    private SupportTicketResponse toTicketResponse(SupportTicket t) {
        return new SupportTicketResponse(
                t.getId(),
                t.getName(),
                t.getEmail(),
                t.getCategory(),
                t.getSubject(),
                t.getMessage(),
                t.getStatus(),
                t.getCreatedAt()
        );
    }
}
