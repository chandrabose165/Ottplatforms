package backend.demo.config;

import backend.demo.entity.*;
import backend.demo.repository.*;
import java.util.List;
import java.util.Set;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Initializes essential platform configuration, billing tiers, and an initial
 * administrator account only when absent. Does NOT insert dummy catalog,
 * movies, series, live channels, sports matches, games, or kids content.
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private static final List<String> LEGACY_DEMO_MEDIA_IDS = List.of(
            "kalki-2898", "oppenheimer", "wild-planet", "dune-two", "rrr", "top-gun",
            "avatar-1", "avatar-2", "interstellar", "joker", "pushpa-rise", "the-boys",
            "spider-man", "inception", "night-agent", "monsoon-letters", "seaside-promises",
            "no-one-upstairs", "the-whispering-hall", "the-martian",
            "cosmo-pups", "tiny-explorers", "magic-sketchbook"
    );
    private static final List<String> LEGACY_DEMO_GAME_IDS = List.of(
            "neon-drift", "starfall", "tactics-lab", "wordweave", "rift-runners", "wild-atlas"
    );
    private static final List<String> LEGACY_DEMO_SPORTS_IDS = List.of(
            "ipl-mi-csk", "ind-aus-odi", "epl-ars-liv", "f1-yas"
    );
    private static final Set<String> LEGACY_DEMO_CHANNEL_NAMES = Set.of(
            "Star Sports 1", "Star Plus", "Zee TV", "Sony LIV", "News18 India", "MTV India"
    );

    private final SubscriptionPlanRepository planRepo;
    private final UserAccountRepository userRepo;
    private final UserProfileRepository profileRepo;
    private final PlatformSettingsRepository settingsRepo;
    private final UserNotificationRepository notificationRepo;
    private final MediaItemRepository mediaRepo;
    private final GameItemRepository gameRepo;
    private final SportsEventRepository sportsRepo;
    private final LiveChannelRepository channelRepo;
    private final UserFavoriteRepository favoriteRepo;
    private final ProfileWatchRecordRepository watchRepo;
    private final MediaRatingRepository ratingRepo;
    private final UserDownloadRepository downloadRepo;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(
            SubscriptionPlanRepository planRepo,
            UserAccountRepository userRepo,
            UserProfileRepository profileRepo,
            PlatformSettingsRepository settingsRepo,
            UserNotificationRepository notificationRepo,
            MediaItemRepository mediaRepo,
            GameItemRepository gameRepo,
            SportsEventRepository sportsRepo,
            LiveChannelRepository channelRepo,
            UserFavoriteRepository favoriteRepo,
            ProfileWatchRecordRepository watchRepo,
            MediaRatingRepository ratingRepo,
            UserDownloadRepository downloadRepo,
            PasswordEncoder passwordEncoder) {
        this.planRepo = planRepo;
        this.userRepo = userRepo;
        this.profileRepo = profileRepo;
        this.settingsRepo = settingsRepo;
        this.notificationRepo = notificationRepo;
        this.mediaRepo = mediaRepo;
        this.gameRepo = gameRepo;
        this.sportsRepo = sportsRepo;
        this.channelRepo = channelRepo;
        this.favoriteRepo = favoriteRepo;
        this.watchRepo = watchRepo;
        this.ratingRepo = ratingRepo;
        this.downloadRepo = downloadRepo;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        purgeLegacyDemoCatalog();
        seedSubscriptionPlans();
        seedPlatformSettings();
        ensureDefaultAdminAccount();
    }

    private void purgeLegacyDemoCatalog() {
        for (String mediaId : LEGACY_DEMO_MEDIA_IDS) {
            if (mediaRepo.existsById(mediaId)) {
                favoriteRepo.deleteByMediaId(mediaId);
                watchRepo.deleteByMediaId(mediaId);
                ratingRepo.deleteByMediaId(mediaId);
                downloadRepo.deleteByMediaId(mediaId);
                mediaRepo.deleteById(mediaId);
            }
        }
        gameRepo.deleteAllByIdInBatch(LEGACY_DEMO_GAME_IDS.stream().filter(gameRepo::existsById).toList());
        sportsRepo.deleteAllByIdInBatch(LEGACY_DEMO_SPORTS_IDS.stream().filter(sportsRepo::existsById).toList());
        for (LiveChannel ch : channelRepo.findAllByOrderByIdAsc()) {
            if (ch.getId() != null && ch.getId() <= 6L && LEGACY_DEMO_CHANNEL_NAMES.contains(ch.getName())) {
                channelRepo.deleteById(ch.getId());
            }
        }
    }

    private void seedSubscriptionPlans() {
        if (planRepo.count() > 0) {
            backfillPlanMetadata();
            return;
        }

        SubscriptionPlan mobile = new SubscriptionPlan();
        mobile.setId("mobile");
        mobile.setName("Mobile");
        mobile.setPrice("₹149");
        mobile.setPriceAmount(149);
        mobile.setQuarterlyPriceAmount(399);
        mobile.setYearlyPriceAmount(999);
        mobile.setPeriod("/month");
        mobile.setQuality("HD Quality");
        mobile.setMaxVideoQuality("720p");
        mobile.setDevices("1 Device");
        mobile.setMaxScreens(1);
        mobile.setAdsFree(false);
        mobile.setDownloadsAllowed(false);
        mobile.setFeatures(List.of("HD Streaming", "1 Screen", "Mobile & Tablet", "Ads included"));
        mobile.setColor("from-slate-700 to-slate-800");
        mobile.setHighlight(false);
        mobile.setSortOrder(1);

        SubscriptionPlan premium = new SubscriptionPlan();
        premium.setId("premium");
        premium.setName("Premium");
        premium.setPrice("₹299");
        premium.setPriceAmount(299);
        premium.setQuarterlyPriceAmount(799);
        premium.setYearlyPriceAmount(1499);
        premium.setPeriod("/month");
        premium.setQuality("Full HD");
        premium.setMaxVideoQuality("1080p");
        premium.setDevices("2 Devices");
        premium.setMaxScreens(2);
        premium.setAdsFree(true);
        premium.setDownloadsAllowed(true);
        premium.setFeatures(List.of("Full HD Streaming", "2 Screens", "All Devices", "Ad-free"));
        premium.setColor("from-blue-700 to-blue-900");
        premium.setHighlight(true);
        premium.setBadge("Most Popular");
        premium.setSortOrder(2);

        SubscriptionPlan family = new SubscriptionPlan();
        family.setId("family");
        family.setName("Family");
        family.setPrice("₹499");
        family.setPriceAmount(499);
        family.setQuarterlyPriceAmount(1299);
        family.setYearlyPriceAmount(2499);
        family.setPeriod("/month");
        family.setQuality("4K Quality");
        family.setMaxVideoQuality("4K");
        family.setDevices("6 Devices");
        family.setMaxScreens(6);
        family.setAdsFree(true);
        family.setDownloadsAllowed(true);
        family.setFeatures(List.of("4K Ultra HD", "6 Screens", "All Devices", "Ad-free + Downloads"));
        family.setColor("from-purple-700 to-purple-900");
        family.setHighlight(false);
        family.setSortOrder(3);

        planRepo.saveAll(List.of(mobile, premium, family));
    }

    private void backfillPlanMetadata() {
        List<SubscriptionPlan> existing = planRepo.findAllByOrderBySortOrderAsc();
        boolean changed = false;
        for (SubscriptionPlan plan : existing) {
            if ("mobile".equals(plan.getId())) {
                if (plan.getQuarterlyPriceAmount() == null) { plan.setQuarterlyPriceAmount(399); changed = true; }
                if (plan.getYearlyPriceAmount() == null) { plan.setYearlyPriceAmount(999); changed = true; }
                if (plan.getMaxScreens() <= 1 && plan.getMaxVideoQuality() == null) {
                    plan.setMaxVideoQuality("720p");
                    plan.setMaxScreens(1);
                    changed = true;
                }
            } else if ("premium".equals(plan.getId())) {
                if (plan.getQuarterlyPriceAmount() == null) { plan.setQuarterlyPriceAmount(799); changed = true; }
                if (plan.getYearlyPriceAmount() == null) { plan.setYearlyPriceAmount(1499); changed = true; }
                if (plan.getMaxScreens() < 2) {
                    plan.setMaxVideoQuality("1080p");
                    plan.setMaxScreens(2);
                    plan.setAdsFree(true);
                    plan.setDownloadsAllowed(true);
                    changed = true;
                }
            } else if ("family".equals(plan.getId())) {
                if (plan.getQuarterlyPriceAmount() == null) { plan.setQuarterlyPriceAmount(1299); changed = true; }
                if (plan.getYearlyPriceAmount() == null) { plan.setYearlyPriceAmount(2499); changed = true; }
                if (plan.getMaxScreens() < 6) {
                    plan.setMaxVideoQuality("4K");
                    plan.setMaxScreens(6);
                    plan.setAdsFree(true);
                    plan.setDownloadsAllowed(true);
                    changed = true;
                }
            }
        }
        if (changed) {
            planRepo.saveAll(existing);
        }
    }

    private void seedPlatformSettings() {
        if (settingsRepo.existsById(1L)) return;
        PlatformSettings settings = new PlatformSettings();
        settings.setId(1L);
        settings.setRegistrationsOpen(true);
        settings.setMaintenanceMode(false);
        settings.setEmailNotifications(true);
        settingsRepo.save(settings);
    }

    private void ensureDefaultAdminAccount() {
        UserAccount existingAdmin = userRepo.findAllByOrderByIdAsc().stream()
                .filter(u -> "ADMIN".equalsIgnoreCase(u.getRole()))
                .findFirst()
                .orElse(null);
        UserAccount emailOwner = userRepo.findByEmailIgnoreCase("cineflix@gmail.com").orElse(null);
        if (existingAdmin != null) {
            if (emailOwner != null && !emailOwner.getId().equals(existingAdmin.getId())) {
                throw new IllegalStateException("The demo admin email is already assigned to another account.");
            }
            if (!"cineflix@gmail.com".equalsIgnoreCase(existingAdmin.getEmail())) {
                existingAdmin.setEmail("cineflix@gmail.com");
                userRepo.save(existingAdmin);
            }
            createDefaultProfiles(existingAdmin.getId());
            return;
        }
        if (emailOwner != null) {
            throw new IllegalStateException("The demo admin email is already assigned to another account.");
        }

        UserAccount admin = new UserAccount();
        admin.setName("Administrator");
        admin.setEmail("cineflix@gmail.com");
        admin.setPasswordHash(passwordEncoder.encode("cineflick123"));
        admin.setPlan("Premium");
        admin.setStatus("Active");
        admin.setRole("ADMIN");
        admin = userRepo.save(admin);

        createDefaultProfiles(admin.getId());
    }

    public void createDefaultProfiles(Long userId) {
        if (!profileRepo.findByUserIdOrderByDefaultProfileDescDbIdAsc(userId).isEmpty()) return;
        profileRepo.saveAll(List.of(
                profile(userId, "Person", "Personal", "Your own recommendations", "user", null,
                        "from-red-500/30 to-orange-500/20", true),
                profile(userId, "Family", "Family", "A shared household profile", "grid", null,
                        "from-orange-500/30 to-red-500/20", true),
                profile(userId, "Kid", "Kids", "Safe, kid-friendly entertainment", "kids", null,
                        "from-amber-500/30 to-orange-500/20", true)));
    }

    public void createDefaultNotifications(Long userId) {
        if (!notificationRepo.findByUserIdOrderByCreatedAtDesc(userId).isEmpty()) return;
        UserNotification welcome = new UserNotification();
        welcome.setUserId(userId);
        welcome.setTitle("Welcome to Cineflick");
        welcome.setMessage("Explore Movies, Series, Live TV, Sports, Games, and Kids.");
        welcome.setType("info");
        welcome.setRead(false);
        notificationRepo.save(welcome);
    }

    private UserProfile profile(Long userId, String profileId, String label, String description,
            String icon, String avatar, String accent, boolean isDefault) {
        UserProfile p = new UserProfile();
        p.setUserId(userId);
        p.setProfileId(profileId);
        p.setLabel(label);
        p.setDescription(description);
        p.setIcon(icon);
        p.setAvatar(avatar);
        p.setAccent(accent);
        p.setDefaultProfile(isDefault);
        return p;
    }
}
