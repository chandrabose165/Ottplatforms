package backend.demo.config;

import backend.demo.entity.*;
import backend.demo.repository.*;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class DataSeeder implements CommandLineRunner {

    private final MediaItemRepository mediaRepo;
    private final SubscriptionPlanRepository planRepo;
    private final GameItemRepository gameRepo;
    private final LiveChannelRepository channelRepo;
    private final UserAccountRepository userRepo;
    private final UserProfileRepository profileRepo;
    private final UserFavoriteRepository favoriteRepo;
    private final UserSubscriptionRepository subscriptionRepo;
    private final PaymentTransactionRepository paymentRepo;
    private final PlatformSettingsRepository settingsRepo;
    private final ActivityLogRepository activityRepo;
    private final UserNotificationRepository notificationRepo;
    private final SportsEventRepository sportsRepo;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(
            MediaItemRepository mediaRepo,
            SubscriptionPlanRepository planRepo,
            GameItemRepository gameRepo,
            LiveChannelRepository channelRepo,
            UserAccountRepository userRepo,
            UserProfileRepository profileRepo,
            UserFavoriteRepository favoriteRepo,
            UserSubscriptionRepository subscriptionRepo,
            PaymentTransactionRepository paymentRepo,
            PlatformSettingsRepository settingsRepo,
            ActivityLogRepository activityRepo,
            UserNotificationRepository notificationRepo,
            SportsEventRepository sportsRepo,
            PasswordEncoder passwordEncoder) {
        this.mediaRepo = mediaRepo;
        this.planRepo = planRepo;
        this.gameRepo = gameRepo;
        this.channelRepo = channelRepo;
        this.userRepo = userRepo;
        this.profileRepo = profileRepo;
        this.favoriteRepo = favoriteRepo;
        this.subscriptionRepo = subscriptionRepo;
        this.paymentRepo = paymentRepo;
        this.settingsRepo = settingsRepo;
        this.activityRepo = activityRepo;
        this.notificationRepo = notificationRepo;
        this.sportsRepo = sportsRepo;
        this.passwordEncoder = passwordEncoder;
    }

    private static String unsplash(String id, int w) {
        return "https://images.unsplash.com/" + id + "?auto=format&fit=crop&w=" + w + "&q=85";
    }

    @Override
    @Transactional
    public void run(String... args) {
        seedMediaCatalog();
        seedSubscriptionPlans();
        seedGames();
        seedLiveChannels();
        seedSportsEvents();
        seedPlatformSettings();
        seedUsersAndPayments();
        seedActivityLogs();
    }

    private void seedMediaCatalog() {
        Instant baseTime = Instant.now().minus(30, ChronoUnit.DAYS);

        List<MediaItem> items = List.of(
                media("kalki-2898", "KALKI 2898-AD",
                        "The Future Begins Again",
                        "In a dystopian future, an ancient warrior awakens to fulfil a prophecy that will decide the fate of mankind. A mythological saga set 876 years from now.",
                        "Sci-fi", List.of("Telugu", "Hindi", "Tamil", "Kannada", "Malayalam"),
                        2024, "8.5", "8.5", "Movie", "3h 1m", 0,
                        "/kalki-2898-ad-poster.png", "/kalki-2898-ad-poster.png",
                        "Cineflick Original", List.of("Action", "Mythology", "Sci-fi"),
                        true, 1, false, null, null, null, baseTime.plusSeconds(1)),

                media("dune-two", "Dune: Part Two", null,
                        "Paul Atreides unites with Chani and the Fremen while seeking revenge against those who destroyed his family.",
                        "Sci-fi", List.of("English", "Hindi", "Telugu"),
                        2024, "8.8", null, "Movie", "2h 46m", 68,
                        unsplash("photo-1509316785289-025f5b846b35", 900), null,
                        null, List.of(), false, null, true, null, null, null, baseTime.plusSeconds(20)),

                media("the-boys", "The Boys", null,
                        "A group of vigilantes set out to take down corrupt superheroes who abuse their superpowers.",
                        "Action", List.of("English", "Hindi"),
                        2024, "8.7", null, "Series", "60 min", 45,
                        unsplash("photo-1536440136628-849c177e76a1", 900), null,
                        null, List.of(), false, null, true, 4, 32, "Ongoing", baseTime.plusSeconds(19)),

                media("spider-man", "Spider-Man: NWH", null,
                        "With Spider-Man's identity revealed, Peter asks Doctor Strange for help, bringing enemies from other worlds.",
                        "Action", List.of("English", "Hindi", "Telugu", "Tamil"),
                        2021, "8.3", null, "Movie", "2h 28m", 82,
                        unsplash("photo-1635805737707-575885ab0820", 900), null,
                        null, List.of(), false, null, true, null, null, null, baseTime.plusSeconds(18)),

                media("rrr", "RRR", null,
                        "A fictional story about two legendary revolutionaries and their journey away from home and their epic fight against the British.",
                        "Action", List.of("Telugu", "Hindi", "Tamil", "Kannada", "Malayalam"),
                        2022, "7.9", null, "Movie", "3h 7m", 0,
                        unsplash("photo-1574267432553-4b4628081c31", 900), null,
                        null, List.of(), false, null, true, null, null, null, baseTime.plusSeconds(17)),

                media("avatar-2", "Avatar: The Way of Water", null,
                        "Jake Sully lives with his newfound family formed on the planet of Pandora while trouble brews.",
                        "Sci-fi", List.of("English", "Hindi", "Telugu", "Tamil"),
                        2022, "7.6", null, "Movie", "3h 12m", 0,
                        unsplash("photo-1446776653964-20c1d3a81b06", 900), null,
                        null, List.of(), false, null, true, null, null, null, baseTime.plusSeconds(16)),

                media("pushpa-rise", "Pushpa: The Rise", null,
                        "A laborer rises through the ranks of a red sandalwood smuggling syndicate, while facing threats from police and competitors.",
                        "Action", List.of("Telugu", "Hindi", "Tamil", "Kannada", "Malayalam"),
                        2021, "7.6", null, "Movie", "3h 59m", 0,
                        unsplash("photo-1612036782180-6f0b6cd846fe", 900), null,
                        null, List.of(), false, null, true, null, null, null, baseTime.plusSeconds(15)),

                media("monsoon-letters", "Letters in the Monsoon", null,
                        "Two childhood friends reconnect in a rain-soaked hometown and discover that some feelings never fade.",
                        "Romance", List.of("Telugu", "Hindi"),
                        2025, "8.1", null, "Movie", "2h 8m", 0,
                        unsplash("photo-1522673607200-164d1b6ce486", 900), null,
                        null, List.of(), false, null, true, null, null, null, baseTime.plusSeconds(14)),

                media("seaside-promises", "Seaside Promises", null,
                        "A chance meeting on a quiet coast brings two strangers together for one unforgettable summer.",
                        "Romance", List.of("English", "Hindi"),
                        2024, "7.9", null, "Movie", "1h 58m", 0,
                        unsplash("photo-1474552226712-ac0f0961a954", 900), null,
                        null, List.of(), false, null, true, null, null, null, baseTime.plusSeconds(13)),

                media("the-whispering-hall", "The Whispering Hall", null,
                        "A family moves into an old hill house where the walls seem to remember every secret.",
                        "Horror", List.of("Hindi", "Telugu"),
                        2025, "7.8", null, "Movie", "1h 52m", 0,
                        unsplash("photo-1509248961158-e54f6934749c", 900), null,
                        null, List.of(), false, null, true, null, null, null, baseTime.plusSeconds(12)),

                media("no-one-upstairs", "No One Upstairs", null,
                        "A night-shift caretaker hears footsteps on a floor that has been sealed for decades.",
                        "Horror", List.of("English", "Hindi"),
                        2024, "7.6", null, "Movie", "1h 47m", 0,
                        unsplash("photo-1518709268805-4e9042af9f23", 900), null,
                        null, List.of(), false, null, true, null, null, null, baseTime.plusSeconds(11)),

                media("interstellar", "Interstellar", null,
                        "A team of explorers travel through a wormhole in space in an attempt to ensure humanity's survival.",
                        "Sci-fi", List.of("English", "Hindi", "Telugu"),
                        2014, "8.7", null, "Movie", "2h 49m", 0,
                        unsplash("photo-1419242902214-272b3f66ee7a", 900), null,
                        null, List.of(), false, null, true, null, null, null, baseTime.plusSeconds(10)),

                media("inception", "Inception", null,
                        "A thief who steals corporate secrets through dream-sharing technology is given the inverse task of planting an idea.",
                        "Thriller", List.of("English", "Hindi"),
                        2010, "8.8", null, "Movie", "2h 28m", 0,
                        unsplash("photo-1478720568477-152d9b164e26", 900), null,
                        null, List.of(), false, null, true, null, null, null, baseTime.plusSeconds(9)),

                media("the-martian", "The Martian", null,
                        "An astronaut becomes stranded on Mars and must improvise in order to survive.",
                        "Sci-fi", List.of("English", "Hindi"),
                        2015, "8.0", null, "Movie", "2h 24m", 30,
                        unsplash("photo-1446776653964-20c1d3a81b06", 900), null,
                        null, List.of(), false, null, true, null, null, null, baseTime.plusSeconds(8)),

                media("joker", "Joker", null,
                        "In Gotham City, mentally troubled comedian Arthur Fleck is disregarded and mistreated by society.",
                        "Drama", List.of("English", "Hindi"),
                        2019, "8.4", null, "Movie", "2h 2m", 0,
                        unsplash("photo-1509347528160-9a9e33742cdb", 900), null,
                        null, List.of(), false, null, true, null, null, null, baseTime.plusSeconds(7)),

                media("avatar-1", "Avatar", null,
                        "A paraplegic Marine dispatched to the moon Pandora falls in love with a native and sides with her people.",
                        "Sci-fi", List.of("English", "Hindi", "Telugu", "Tamil"),
                        2009, "7.9", null, "Movie", "2h 42m", 0,
                        unsplash("photo-1518837695005-2083093ee35b", 900), null,
                        null, List.of(), false, null, true, null, null, null, baseTime.plusSeconds(6)),

                media("top-gun", "Top Gun: Maverick", null,
                        "After thirty years, Maverick is still pushing the envelope as a top naval aviator and must confront the ghosts of his past.",
                        "Action", List.of("English", "Hindi"),
                        2022, "8.3", null, "Movie", "2h 11m", 0,
                        unsplash("photo-1485846234645-a62644f84728", 900), null,
                        null, List.of(), false, null, true, null, null, null, baseTime.plusSeconds(5)),

                media("oppenheimer", "Oppenheimer",
                        "The world forever changes.",
                        "The story of J. Robert Oppenheimer's role in the development of the atomic bomb during World War II.",
                        "Drama", List.of("English", "Hindi"),
                        2023, "8.9", null, "Movie", "3h 0m", 25,
                        "/oppenheimer-poster.png", "/oppenheimer-poster.png",
                        "Award-winning drama", List.of("Drama", "History"),
                        true, 2, true, null, null, null, baseTime.plusSeconds(4)),

                media("wild-planet", "Wild Planet",
                        "The world is wider than you know.",
                        "An awe-inspiring journey through Earth's most remote wildernesses, capturing nature in its rawest form.",
                        "Documentary", List.of("English", "Hindi", "Telugu"),
                        2024, "9.2", null, "Series", "50 min", 0,
                        unsplash("photo-1464822759023-fed622ff2c3b", 900),
                        unsplash("photo-1464822759023-fed622ff2c3b", 1800),
                        "Cineflick documentary", List.of("Nature", "Documentary"),
                        true, 3, true, 1, 6, "Completed", baseTime.plusSeconds(3)),

                media("night-agent", "The Night Agent", null,
                        "An FBI agent working in the basement of the White House takes a call that draws him into a wide-ranging conspiracy.",
                        "Thriller", List.of("English", "Hindi"),
                        2023, "7.7", null, "Series", "45 min", 60,
                        unsplash("photo-1519608487953-e999c86e7455", 900), null,
                        null, List.of(), false, null, true, 2, 20, "Ongoing", baseTime.plusSeconds(2)),

                kidsMedia("cosmo-pups", "Cosmo Pups",
                        "A cheerful crew of space puppies explores friendly moons and solves playful puzzles.",
                        "Animation", List.of("English", "Hindi", "Telugu"), 2025, "8.6", "Series", "22 min",
                        unsplash("photo-1518709268805-4e9042af9f23", 900), baseTime.minusSeconds(10)),

                kidsMedia("tiny-explorers", "Tiny Explorers",
                        "Curious young friends discover talking forests, hidden waterfalls, and gentle wildlife.",
                        "Adventure", List.of("English", "Hindi"), 2024, "8.4", "Series", "25 min",
                        unsplash("photo-1470770841072-f978cf4d019e", 900), baseTime.minusSeconds(20)),

                kidsMedia("magic-sketchbook", "The Magic Sketchbook",
                        "Every doodle comes to life in this heartwarming animated tale about creativity and kindness.",
                        "Family", List.of("English", "Hindi", "Tamil"), 2024, "8.9", "Movie", "1h 28m",
                        unsplash("photo-1519681393784-d120267933ba", 900), baseTime.minusSeconds(30)));

        items.stream()
                .filter(m -> Set.of("spider-man", "avatar-1", "wild-planet").contains(m.getId()))
                .forEach(m -> m.setKidsFriendly(true));

        List<MediaItem> missing = items.stream()
                .filter(m -> !mediaRepo.existsById(m.getId()))
                .toList();
        if (!missing.isEmpty()) {
            mediaRepo.saveAll(missing);
        }

        // Ensure existing seeded items have kidsFriendly flag updated
        mediaRepo.findAllById(List.of("spider-man", "avatar-1", "wild-planet")).forEach(existing -> {
            if (!existing.isKidsFriendly()) {
                existing.setKidsFriendly(true);
                mediaRepo.save(existing);
            }
        });
    }

    private MediaItem kidsMedia(
            String id, String title, String description, String genre,
            List<String> languages, int year, String rating, String type, String duration,
            String image, Instant createdAt) {
        MediaItem m = media(id, title, null, description, genre, languages, year, rating, null,
                type, duration, 0, image, null, "Kids Pick", List.of("Kids", genre),
                false, null, false, null, null, null, createdAt);
        m.setKidsFriendly(true);
        return m;
    }

    private MediaItem media(
            String id, String title, String subtitle, String description,
            String genre, List<String> languages, int year, String rating, String imdb,
            String type, String duration, int progress, String image, String featuredImage,
            String badge, List<String> tags, boolean featured, Integer featuredOrder,
            boolean inCatalog, Integer seasons, Integer episodes, String seriesStatus, Instant createdAt) {
        MediaItem m = new MediaItem();
        m.setId(id);
        m.setTitle(title);
        m.setSubtitle(subtitle);
        m.setDescription(description);
        m.setGenre(genre);
        m.setLanguages(languages);
        m.setYear(year);
        m.setRating(rating);
        m.setImdb(imdb);
        m.setType(type);
        m.setDuration(duration);
        m.setProgress(progress);
        m.setImage(image);
        m.setFeaturedImage(featuredImage);
        m.setBadge(badge);
        m.setTags(tags);
        m.setFeatured(featured);
        m.setFeaturedOrder(featuredOrder);
        m.setInCatalog(inCatalog);
        m.setPublished(true);
        m.setSeasons(seasons);
        m.setEpisodes(episodes);
        m.setSeriesStatus(seriesStatus);
        m.setCreatedAt(createdAt);
        return m;
    }

    private void seedSubscriptionPlans() {
        if (planRepo.count() > 0)
            return;

        SubscriptionPlan mobile = new SubscriptionPlan();
        mobile.setId("mobile");
        mobile.setName("Mobile");
        mobile.setPrice("₹149");
        mobile.setPriceAmount(149);
        mobile.setPeriod("/month");
        mobile.setQuality("HD Quality");
        mobile.setDevices("1 Device");
        mobile.setFeatures(List.of("HD Streaming", "1 Screen", "Mobile & Tablet", "Ads included"));
        mobile.setColor("from-slate-700 to-slate-800");
        mobile.setHighlight(false);
        mobile.setBadge(null);
        mobile.setSortOrder(1);

        SubscriptionPlan premium = new SubscriptionPlan();
        premium.setId("premium");
        premium.setName("Premium");
        premium.setPrice("₹299");
        premium.setPriceAmount(299);
        premium.setPeriod("/month");
        premium.setQuality("Full HD");
        premium.setDevices("2 Devices");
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
        family.setPeriod("/month");
        family.setQuality("4K Quality");
        family.setDevices("6 Devices");
        family.setFeatures(List.of("4K Ultra HD", "6 Screens", "All Devices", "Ad-free + Downloads"));
        family.setColor("from-purple-700 to-purple-900");
        family.setHighlight(false);
        family.setBadge(null);
        family.setSortOrder(3);

        planRepo.saveAll(List.of(mobile, premium, family));
    }

    private void seedGames() {
        if (gameRepo.count() > 0)
            return;

        gameRepo.saveAll(List.of(
                game("neon-drift", "Neon Drift", "Racing",
                        "Own the night in a high-speed race through a city that never sleeps.",
                        "1–4 players", unsplash("photo-1492144534655-ae79c964c9d7", 1000), "from-blue-500/35", 1),
                game("starfall", "Starfall: Outpost", "Adventure",
                        "Explore a forgotten world and uncover the signal beneath the ice.",
                        "1 player", unsplash("photo-1446776811953-b23d57bd21aa", 1000), "from-violet-500/35", 2),
                game("tactics-lab", "Tactics Lab", "Strategy",
                        "Build your squad, outthink your rivals, and claim the arena.",
                        "1–2 players", unsplash("photo-1511512578047-dfb367046420", 1000), "from-amber-500/35", 3),
                game("wordweave", "Wordweave", "Puzzle",
                        "A relaxing puzzle journey where every word changes the world.",
                        "1 player", unsplash("photo-1519681393784-d120267933ba", 1000), "from-emerald-500/35", 4),
                game("rift-runners", "Rift Runners", "Action",
                        "Team up for a fast, fearless run through shifting dimensions.",
                        "1–4 players", unsplash("photo-1518709268805-4e9042af9f23", 1000), "from-rose-500/35", 5),
                game("wild-atlas", "Wild Atlas", "Adventure",
                        "Find your own path across a vast and beautiful wilderness.",
                        "1 player", unsplash("photo-1470770841072-f978cf4d019e", 1000), "from-teal-500/35", 6)));
    }

    private GameItem game(String id, String title, String category, String description,
            String players, String image, String accent, int sortOrder) {
        GameItem g = new GameItem();
        g.setId(id);
        g.setTitle(title);
        g.setCategory(category);
        g.setDescription(description);
        g.setPlayers(players);
        g.setImage(image);
        g.setAccent(accent);
        g.setSortOrder(sortOrder);
        return g;
    }

    private void seedLiveChannels() {
        if (channelRepo.count() > 0)
            return;

        channelRepo.saveAll(List.of(
                channel(1L, "Star Sports 1", "Sports", "2.4M", "from-red-700 to-red-900"),
                channel(2L, "Star Plus", "Entertainment", "1.1M", "from-orange-700 to-orange-900"),
                channel(3L, "Zee TV", "Entertainment", "890K", "from-red-800 to-rose-950"),
                channel(4L, "Sony LIV", "Movies", "650K", "from-red-700 to-red-900"),
                channel(5L, "News18 India", "News", "420K", "from-slate-600 to-slate-800"),
                channel(6L, "MTV India", "Music", "310K", "from-orange-700 to-red-900")));
    }

    private void seedSportsEvents() {
        if (sportsRepo.count() > 0)
            return;

        sportsRepo.saveAll(List.of(
                sport("ipl-mi-csk", "T20 Clash: Mumbai vs Chennai", "Cricket", "Premier T20 League",
                        "MI vs CSK", "Live", "Live Now", "1.8M", "Wankhede Stadium", "from-blue-700 to-indigo-900", 1),
                sport("epl-ars-liv", "Arsenal vs Liverpool", "Football", "Premier League",
                        "ARS vs LIV", "Live", "Live Now", "940K", "Emirates Stadium", "from-red-700 to-rose-900", 2),
                sport("ind-aus-odi", "India vs Australia — 3rd ODI", "Cricket", "International Series",
                        "IND vs AUS", "Upcoming", "Today, 2:00 PM", "410K", "Melbourne Cricket Ground",
                        "from-cyan-700 to-blue-900", 3),
                sport("f1-yas", "Abu Dhabi Grand Prix", "Motorsport", "Formula 1",
                        "Qualifying Highlights", "Highlights", "Replay Available", "285K", "Yas Marina Circuit",
                        "from-amber-700 to-red-900", 4)));
    }

    private SportsEvent sport(String id, String title, String sport, String league, String teams,
            String status, String scheduleTime, String viewers, String venue,
            String color, int sortOrder) {
        SportsEvent e = new SportsEvent();
        e.setId(id);
        e.setTitle(title);
        e.setSport(sport);
        e.setLeague(league);
        e.setTeams(teams);
        e.setStatus(status);
        e.setScheduleTime(scheduleTime);
        e.setViewers(viewers);
        e.setVenue(venue);
        e.setColor(color);
        e.setSortOrder(sortOrder);
        return e;
    }

    private LiveChannel channel(Long id, String name, String category, String viewers, String color) {
        LiveChannel c = new LiveChannel();
        c.setId(id);
        c.setName(name);
        c.setCategory(category);
        c.setViewers(viewers);
        c.setColor(color);
        c.setLive(true);
        return c;
    }

    private void seedPlatformSettings() {
        if (settingsRepo.existsById(1L))
            return;
        PlatformSettings settings = new PlatformSettings();
        settings.setId(1L);
        settings.setRegistrationsOpen(true);
        settings.setMaintenanceMode(false);
        settings.setEmailNotifications(true);
        settingsRepo.save(settings);
    }

    private void seedUsersAndPayments() {
        if (userRepo.count() > 0)
            return;

        String defaultHash = passwordEncoder.encode("cineflick123");

        UserAccount alex = createUser("Alex Morgan", "alex@example.com", defaultHash, "Premium", "Active", "USER");
        UserAccount sam = createUser("Sam Patel", "sam@example.com", defaultHash, "Mobile", "Active", "USER");
        UserAccount jordan = createUser("Jordan Lee", "jordan@example.com", defaultHash, "Family", "Suspended", "USER");
        UserAccount taylor = createUser("Taylor Kim", "taylor@example.com", defaultHash, "Premium", "Active", "USER");
        UserAccount varisa = createUser("Varisa Chandrabose", "varisa@gmail.com", defaultHash, "Premium", "Active",
                "ADMIN");

        userRepo.saveAll(List.of(alex, sam, jordan, taylor, varisa));

        for (UserAccount user : List.of(alex, sam, jordan, taylor, varisa)) {
            createDefaultProfiles(user.getId());
            createDefaultNotifications(user.getId());
        }

        // Seed default favorites matching App.jsx initial state
        for (String mediaId : List.of("dune-two", "rrr", "oppenheimer")) {
            UserFavorite fav = new UserFavorite();
            fav.setUserId(varisa.getId());
            fav.setMediaId(mediaId);
            favoriteRepo.save(fav);
        }

        // Seed active subscription for Varisa matching SettingsPage.jsx
        UserSubscription sub = new UserSubscription();
        sub.setUserId(varisa.getId());
        sub.setPlanId("premium");
        sub.setPlanName("Premium");
        sub.setPrice("₹299");
        sub.setPeriod("/month");
        sub.setQuality("Full HD");
        sub.setDevices("2 Devices");
        sub.setPaymentMethod("UPI");
        sub.setExpiresAt(System.currentTimeMillis() + 30L * 24 * 60 * 60 * 1000);
        sub.setActive(true);
        subscriptionRepo.save(sub);

        Instant now = Instant.now();
        paymentRepo.saveAll(List.of(
                payment("CF-1042", alex.getId(), "Alex Morgan", "Premium", "₹299", 299, "UPI", "Nov 28, 2026", "Paid",
                        now.minus(1, ChronoUnit.DAYS)),
                payment("CF-1041", sam.getId(), "Sam Patel", "Mobile", "₹149", 149, "Card", "Nov 27, 2026", "Paid",
                        now.minus(2, ChronoUnit.DAYS)),
                payment("CF-1040", jordan.getId(), "Jordan Lee", "Family", "₹499", 499, "Wallet", "Nov 26, 2026",
                        "Refunded", now.minus(3, ChronoUnit.DAYS)),
                payment("CF-1039", taylor.getId(), "Taylor Kim", "Premium", "₹299", 299, "UPI", "Nov 25, 2026", "Paid",
                        now.minus(4, ChronoUnit.DAYS))));
    }

    private UserAccount createUser(String name, String email, String hash, String plan, String status, String role) {
        UserAccount u = new UserAccount();
        u.setName(name);
        u.setEmail(email);
        u.setPasswordHash(hash);
        u.setPlan(plan);
        u.setStatus(status);
        u.setRole(role);
        return u;
    }

    public void createDefaultProfiles(Long userId) {
        profileRepo.saveAll(List.of(
                profile(userId, "Person", "Personal", "Your own recommendations", "user", null,
                        "from-red-500/30 to-orange-500/20", true),
                profile(userId, "Family", "Family", "A shared household profile", "grid", null,
                        "from-orange-500/30 to-red-500/20", true),
                profile(userId, "Kid", "Kids", "Safe, kid-friendly entertainment", "kids", null,
                        "from-amber-500/30 to-orange-500/20", true)));
    }

    public void createDefaultNotifications(Long userId) {
        if (notificationRepo.countByUserIdAndReadFalse(userId) > 0)
            return;
        UserNotification n1 = new UserNotification();
        n1.setUserId(userId);
        n1.setTitle("New Release: KALKI 2898-AD");
        n1.setMessage("Now streaming in 5 audio languages in 4K Ultra HD.");
        n1.setType("release");
        n1.setRead(false);

        UserNotification n2 = new UserNotification();
        n2.setUserId(userId);
        n2.setTitle("Continue watching Oppenheimer");
        n2.setMessage("Pick up right where you left off (25% watched).");
        n2.setType("reminder");
        n2.setRead(false);

        notificationRepo.saveAll(List.of(n1, n2));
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

    private PaymentTransaction payment(String id, Long userId, String customer, String plan,
            String amount, int amountValue, String method,
            String date, String status, Instant createdAt) {
        PaymentTransaction p = new PaymentTransaction();
        p.setId(id);
        p.setUserId(userId);
        p.setCustomer(customer);
        p.setPlan(plan);
        p.setAmount(amount);
        p.setAmountValue(amountValue);
        p.setPaymentMethod(method);
        p.setDate(date);
        p.setStatus(status);
        p.setCreatedAt(createdAt);
        return p;
    }

    private void seedActivityLogs() {
        if (activityRepo.count() > 0)
            return;

        Instant now = Instant.now();
        activityRepo.saveAll(List.of(
                log("user", "New User Registered", "alex@example.com", "5m ago", "text-green-400",
                        now.minus(5, ChronoUnit.MINUTES)),
                log("movie", "New Movie Added", "Pushpa: The Rule", "20m ago", "text-blue-400",
                        now.minus(20, ChronoUnit.MINUTES)),
                log("star", "Payment Received", "₹499 — Family Plan", "1h ago", "text-amber-400",
                        now.minus(60, ChronoUnit.MINUTES)),
                log("trendingUp", "RRR crossed 1M streams", "Trending #1", "2h ago", "text-violet-400",
                        now.minus(120, ChronoUnit.MINUTES))));
    }

    private ActivityLog log(String icon, String label, String sub, String timeLabel, String color, Instant createdAt) {
        ActivityLog a = new ActivityLog();
        a.setIcon(icon);
        a.setLabel(label);
        a.setSub(sub);
        a.setTimeLabel(timeLabel);
        a.setColor(color);
        a.setCreatedAt(createdAt);
        return a;
    }
}
