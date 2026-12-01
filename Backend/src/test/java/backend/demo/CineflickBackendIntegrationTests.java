package backend.demo;

import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@ActiveProfiles("test")
class CineflickBackendIntegrationTests {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void publicCatalogFeaturedPlansGamesAndLiveTvMatchFrontendSeed() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/api/featured"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].id").value("kalki-2898"))
                .andExpect(jsonPath("$[0].imdb").value("8.5"))
                .andExpect(jsonPath("$[0].badge").value("Cineflick Original"))
                .andExpect(jsonPath("$[1].id").value("oppenheimer"))
                .andExpect(jsonPath("$[2].id").value("wild-planet"));

        mockMvc.perform(get("/api/catalog"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(19)));

        mockMvc.perform(get("/api/catalog")
                        .param("type", "Series")
                        .param("genre", "Action"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value("the-boys"));

        mockMvc.perform(get("/api/catalog")
                        .param("q", "dune")
                        .param("language", "Telugu"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value("dune-two"));

        mockMvc.perform(get("/api/catalog/home"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.featuredTitles", hasSize(3)))
                .andExpect(jsonPath("$.catalog", hasSize(19)))
                .andExpect(jsonPath("$.continueWatching", hasSize(6)))
                .andExpect(jsonPath("$.topTenMovies", hasSize(10)))
                .andExpect(jsonPath("$.subscriptionPlans", hasSize(3)));

        mockMvc.perform(get("/api/plans"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].id").value("mobile"))
                .andExpect(jsonPath("$[1].id").value("premium"))
                .andExpect(jsonPath("$[1].highlight").value(true))
                .andExpect(jsonPath("$[2].id").value("family"));

        mockMvc.perform(get("/api/games").param("category", "Adventure"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        mockMvc.perform(get("/api/live-tv"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(6)))
                .andExpect(jsonPath("$[0].name").value("Star Sports 1"));
    }

    @Test
    void authProfilesPreferencesPlaybackFavoritesAndSubscriptionFlow() throws Exception {
        // Unauthenticated protected endpoint returns 401
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());

        // Suspended user cannot log in
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"jordan@example.com","password":"cineflick123"}
                                """))
                .andExpect(status().isForbidden());

        // Register a fresh user
        String email = "testuser_" + System.currentTimeMillis() + "@example.com";
        MvcResult regResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Test Viewer",
                                  "email": "%s",
                                  "password": "password123",
                                  "confirm": "password123",
                                  "agreed": true
                                }
                                """.formatted(email)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.name").value("Test Viewer"))
                .andExpect(jsonPath("$.user.membership").value("FREE"))
                .andExpect(jsonPath("$.profiles", hasSize(3)))
                .andExpect(jsonPath("$.profiles[0].id").value("Person"))
                .andExpect(jsonPath("$.watchCounts").isMap())
                .andReturn();

        Map<String, Object> regMap = objectMapper.readValue(
                regResult.getResponse().getContentAsString(),
                new TypeReference<Map<String, Object>>() {});
        String token = (String) regMap.get("token");

        // Create custom profile
        MvcResult profileRes = mockMvc.perform(post("/api/profiles")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"label":"MovieBuff","avatar":"🚀"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.label").value("MovieBuff"))
                .andExpect(jsonPath("$.avatar").value("🚀"))
                .andReturn();

        Map<String, Object> profileMap = objectMapper.readValue(
                profileRes.getResponse().getContentAsString(),
                new TypeReference<Map<String, Object>>() {});
        String customProfileId = (String) profileMap.get("id");

        // Toggle favorite (catalog item + Home featured KALKI 2898-AD + Kids item)
        mockMvc.perform(put("/api/favorites/rrr/toggle")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.favoriteIds", hasItem("rrr")));

        mockMvc.perform(put("/api/favorites/kalki-2898/toggle")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.favoriteIds", hasItem("kalki-2898")))
                .andExpect(jsonPath("$.items[*].id", hasItem("kalki-2898")));

        mockMvc.perform(put("/api/favorites/cosmo-pups/toggle")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.favoriteIds", hasItem("cosmo-pups")))
                .andExpect(jsonPath("$.items[*].id", hasItem("cosmo-pups")));

        mockMvc.perform(get("/api/favorites")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.favoriteIds", hasItems("rrr", "kalki-2898", "cosmo-pups")))
                .andExpect(jsonPath("$.items", hasSize(3)));

        // Continue Watching is initially empty for an authenticated user who hasn't watched anything
        mockMvc.perform(get("/api/catalog/home")
                        .header("Authorization", "Bearer " + token)
                        .param("profileId", customProfileId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.continueWatching", hasSize(0)));

        // Start playback once -> watchCount=1, so NOT yet in Most Watched on This Profile (> 1 required)
        mockMvc.perform(post("/api/playback/start")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"profileId":"%s","mediaId":"rrr"}
                                """.formatted(customProfileId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.watchCount").value(1))
                .andExpect(jsonPath("$.hasSubscription").value(false));

        mockMvc.perform(get("/api/catalog/home")
                        .header("Authorization", "Bearer " + token)
                        .param("profileId", customProfileId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mostWatched", hasSize(0)));

        // Start playback a second time -> watchCount=2, now included in Most Watched on This Profile
        mockMvc.perform(post("/api/playback/start")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"profileId":"%s","mediaId":"rrr"}
                                """.formatted(customProfileId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.watchCount").value(2));

        mockMvc.perform(get("/api/catalog/home")
                        .header("Authorization", "Bearer " + token)
                        .param("profileId", customProfileId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mostWatched", hasSize(1)))
                .andExpect(jsonPath("$.mostWatched[0].id").value("rrr"));

        mockMvc.perform(put("/api/playback/rrr/progress")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"profileId":"%s","elapsedSeconds":60,"progress":20,"quality":"4K","audio":"Telugu","subs":"English"}
                                """.formatted(customProfileId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.previewExpired").value(true))
                .andExpect(jsonPath("$.quality").value("4K"));

        // Continue Watching now shows only the paused/closed watched title and stream resumes at elapsedSeconds=60
        mockMvc.perform(get("/api/catalog/home")
                        .header("Authorization", "Bearer " + token)
                        .param("profileId", customProfileId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.continueWatching", hasSize(1)))
                .andExpect(jsonPath("$.continueWatching[0].id").value("rrr"))
                .andExpect(jsonPath("$.continueWatching[0].progress").value(20));

        mockMvc.perform(get("/api/playback/rrr/stream")
                        .header("Authorization", "Bearer " + token)
                        .param("profileId", customProfileId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elapsedSeconds").value(60))
                .andExpect(jsonPath("$.progress").value(20));

        // Activate Premium subscription via demo checkout
        mockMvc.perform(post("/api/subscriptions/activate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"planId":"premium","paymentMethod":"UPI"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("premium"))
                .andExpect(jsonPath("$.name").value("Premium"))
                .andExpect(jsonPath("$.active").value(true));

        // Now previewExpired is false
        mockMvc.perform(put("/api/playback/rrr/progress")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"profileId":"%s","elapsedSeconds":120}
                                """.formatted(customProfileId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasSubscription").value(true))
                .andExpect(jsonPath("$.previewExpired").value(false));

        // Rate media (5 stars boosts title into Home Top 5 Top Rated) & update preferences
        mockMvc.perform(put("/api/ratings/kalki-2898")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"rating":5}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rating").value(5));

        mockMvc.perform(get("/api/ratings")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$['kalki-2898']").value(5));

        mockMvc.perform(get("/api/catalog/home")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.topRated", hasSize(5)))
                .andExpect(jsonPath("$.topRated[0].id").value("kalki-2898"));

        // Watching a title and giving it a good rating puts it at the top of Trending Now
        mockMvc.perform(put("/api/ratings/rrr")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"rating":5}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rating").value(5));

        mockMvc.perform(get("/api/catalog/home")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trending", hasSize(8)))
                .andExpect(jsonPath("$.trending[0].id").value("rrr"));

        mockMvc.perform(put("/api/settings/preferences")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"autoplay":false,"dataSaver":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.autoplay").value(false))
                .andExpect(jsonPath("$.notifications").value(true))
                .andExpect(jsonPath("$.dataSaver").value(true));

        // Delete custom profile
        mockMvc.perform(delete("/api/profiles/" + customProfileId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
    }

    @Test
    void adminEndpointsManageContentUsersPaymentsAnalyticsAndSettings() throws Exception {
        // Unauthorized access blocked
        mockMvc.perform(get("/api/admin/dashboard"))
                .andExpect(status().isUnauthorized());

        String userToken = loginAndGetToken("alex@example.com", "cineflick123");
        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        String adminToken = loginAndGetToken("varisa@gmail.com", "cineflick123");

        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stats", hasSize(3)))
                .andExpect(jsonPath("$.recentActivity", not(empty())));

        // Create a draft Web Series via admin API
        MvcResult createRes = mockMvc.perform(post("/api/admin/content")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Orbit Zero",
                                  "type": "Series",
                                  "genre": "Sci-fi",
                                  "description": "Deep space thriller series",
                                  "year": 2026,
                                  "languages": ["English", "Hindi"],
                                  "rating": "8.4",
                                  "seasons": 2,
                                  "episodes": 16,
                                  "episodeDurationMinutes": 48,
                                  "seriesStatus": "Ongoing",
                                  "published": false
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Orbit Zero"))
                .andExpect(jsonPath("$.published").value(false))
                .andExpect(jsonPath("$.duration").value("48 min"))
                .andReturn();

        Map<String, Object> created = objectMapper.readValue(
                createRes.getResponse().getContentAsString(),
                new TypeReference<Map<String, Object>>() {});
        String createdId = (String) created.get("id");

        // Publish & verify it shows in catalog and genre feed, then delete
        mockMvc.perform(patch("/api/admin/content/" + createdId + "/publish")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.published").value(true));

        mockMvc.perform(get("/api/catalog").param("genre", "Sci-fi"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(createdId)));

        mockMvc.perform(get("/api/catalog/home").param("genre", "Sci-fi"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trending[*].id", hasItem(createdId)));

        mockMvc.perform(delete("/api/admin/content/" + createdId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        // Analytics
        mockMvc.perform(get("/api/admin/analytics").param("range", "7 days")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.streams").value("184,320"))
                .andExpect(jsonPath("$.bars", hasSize(7)));

        // Payments filter & refund
        mockMvc.perform(get("/api/admin/payments").param("status", "Paid")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].status", everyItem(equalTo("Paid"))));

        mockMvc.perform(patch("/api/admin/payments/CF-1041/refund")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("Refunded"));

        // Settings toggle registrationsOpen -> blocks register -> restore
        mockMvc.perform(put("/api/admin/settings")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"registrationsOpen":false,"maintenanceMode":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.registrationsOpen").value(false))
                .andExpect(jsonPath("$.maintenanceMode").value(true));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Blocked","email":"blocked@example.com","password":"password123"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/admin/settings")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"registrationsOpen":true,"maintenanceMode":false}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.registrationsOpen").value(true));
    }

    @Test
    void allUiButtonEndpointsWorkEndToEnd() throws Exception {
        // Sports, Kids, Live TV Play, Game Launch, Support Pages & Contact
        mockMvc.perform(get("/api/sports"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].status").value("Live"));

        mockMvc.perform(get("/api/kids"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(6)));

        mockMvc.perform(post("/api/live-tv/1/watch"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Star Sports 1"))
                .andExpect(jsonPath("$.status").value("Playing"));

        mockMvc.perform(post("/api/games/neon-drift/launch"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Neon Drift"))
                .andExpect(jsonPath("$.status").value("Launched"));

        mockMvc.perform(get("/api/support/pages/privacy-policy"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Privacy Policy"));

        mockMvc.perform(get("/api/support/faq"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", not(empty())));

        mockMvc.perform(post("/api/support/contact")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Guest","email":"guest@example.com","subject":"Billing help","message":"Need invoice"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("Open"));

        // OAuth Social Login (Google)
        MvcResult oauthRes = mockMvc.perform(post("/api/auth/oauth")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"provider":"Google"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value("google.user@cineflick.com"))
                .andReturn();

        Map<String, Object> oauthMap = objectMapper.readValue(
                oauthRes.getResponse().getContentAsString(),
                new TypeReference<Map<String, Object>>() {});
        String token = (String) oauthMap.get("token");

        // Forgot & Reset Password for varisa@gmail.com
        MvcResult forgotRes = mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"varisa@gmail.com"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resetCode").isNotEmpty())
                .andReturn();

        Map<String, Object> forgotMap = objectMapper.readValue(
                forgotRes.getResponse().getContentAsString(),
                new TypeReference<Map<String, Object>>() {});
        String resetCode = (String) forgotMap.get("resetCode");

        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"varisa@gmail.com","resetCode":"%s","newPassword":"newpass123"}
                                """.formatted(resetCode)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Password updated successfully"));

        // Restore varisa password back to cineflick123 via login check + second reset
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"varisa@gmail.com","password":"newpass123"}
                                """))
                .andExpect(status().isOk());

        MvcResult restoreForgotRes = mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"varisa@gmail.com"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        String restoreCode = (String) objectMapper.readValue(
                restoreForgotRes.getResponse().getContentAsString(),
                new TypeReference<Map<String, Object>>() {}).get("resetCode");
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"varisa@gmail.com","resetCode":"%s","newPassword":"cineflick123"}
                                """.formatted(restoreCode)))
                .andExpect(status().isOk());

        // Notifications
        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount", greaterThanOrEqualTo(1)));

        mockMvc.perform(post("/api/notifications/read-all")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(0));

        // Downloads & Media Details (Cast, Trailers, Similar)
        mockMvc.perform(post("/api/downloads/dune-two")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"quality":"4K"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.mediaId").value("dune-two"))
                .andExpect(jsonPath("$.quality").value("4K"));

        mockMvc.perform(get("/api/catalog/dune-two/details")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cast", not(empty())))
                .andExpect(jsonPath("$.trailers", not(empty())))
                .andExpect(jsonPath("$.similar", not(empty())))
                .andExpect(jsonPath("$.downloaded").value(true));

        mockMvc.perform(get("/api/downloads")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mockMvc.perform(delete("/api/downloads/dune-two")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // Watch History
        mockMvc.perform(post("/api/playback/start")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"profileId":"Person","mediaId":"oppenheimer"}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/history")
                        .param("profileId", "Person")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].media.id").value("oppenheimer"));

        mockMvc.perform(delete("/api/history")
                        .param("profileId", "Person")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // Parental Controls
        mockMvc.perform(put("/api/parental-controls")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"pinEnabled":true,"pinCode":"4321","maxAgeRating":"UA 13+","kidsModeLocked":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pinEnabled").value(true))
                .andExpect(jsonPath("$.maxAgeRating").value("UA 13+"));

        mockMvc.perform(post("/api/parental-controls/verify-pin")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"pin":"4321"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true));

        // Authenticated Support Ticket
        mockMvc.perform(post("/api/support/tickets")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"category":"Playback","subject":"4K buffering","message":"Check bitrate"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.subject").value("4K buffering"));

        // Playback Stream & 3 Track Selectors (Quality, Audio Language, Subtitles)
        mockMvc.perform(get("/api/playback/kalki-2898/stream")
                        .header("Authorization", "Bearer " + token)
                        .param("profileId", "Person"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mediaId").value("kalki-2898"))
                .andExpect(jsonPath("$.selectedQuality").value("1080p"))
                .andExpect(jsonPath("$.qualityInfo.resolution").value("1920x1080"))
                .andExpect(jsonPath("$.selectedAudio").value("Telugu"))
                .andExpect(jsonPath("$.selectedSubtitles").value("English"))
                .andExpect(jsonPath("$.subtitleInfo.enabled").value(true))
                .andExpect(jsonPath("$.subtitleInfo.cues", not(empty())));

        mockMvc.perform(put("/api/playback/kalki-2898/tracks")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"profileId":"Person","quality":"4K","audio":"Hindi","subs":"Telugu"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.selectedQuality").value("4K"))
                .andExpect(jsonPath("$.qualityInfo.resolution").value("3840x2160"))
                .andExpect(jsonPath("$.qualityInfo.bitrateMbps").value("20 Mbps"))
                .andExpect(jsonPath("$.selectedAudio").value("Hindi"))
                .andExpect(jsonPath("$.audioInfo.language").value("Hindi"))
                .andExpect(jsonPath("$.selectedSubtitles").value("Telugu"))
                .andExpect(jsonPath("$.subtitleInfo.enabled").value(true))
                .andExpect(jsonPath("$.subtitleInfo.cues[0].text", containsString("KALKI 2898-AD")));

        mockMvc.perform(put("/api/playback/kalki-2898/tracks")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"profileId":"Person","subs":"Off"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.selectedQuality").value("4K"))
                .andExpect(jsonPath("$.selectedAudio").value("Hindi"))
                .andExpect(jsonPath("$.selectedSubtitles").value("Off"))
                .andExpect(jsonPath("$.subtitleInfo.enabled").value(false))
                .andExpect(jsonPath("$.subtitleInfo.cues", hasSize(0)));

        // Same 3 controls work across Kids, Live TV, and Sports videos + WebVTT endpoint
        mockMvc.perform(get("/api/playback/cosmo-pups/stream")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Cosmo Pups"))
                .andExpect(jsonPath("$.availableQualities", hasSize(4)));

        mockMvc.perform(put("/api/playback/live-1/tracks")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"profileId":"Person","quality":"720p","audio":"Telugu","subs":"Hindi"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Star Sports 1"))
                .andExpect(jsonPath("$.selectedQuality").value("720p"))
                .andExpect(jsonPath("$.selectedAudio").value("Telugu"))
                .andExpect(jsonPath("$.selectedSubtitles").value("Hindi"));

        mockMvc.perform(get("/api/playback/ipl-mi-csk/stream")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("T20 Clash: Mumbai vs Chennai"));

        mockMvc.perform(get("/api/playback/dune-two/subtitles.vtt").param("lang", "Hindi"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("WEBVTT")))
                .andExpect(content().string(containsString("Dune: Part Two")));
    }

    @Test
    void movieUploadFfmpegTranscodingAudioSubtitlesAndHlsStreamingFlow() throws Exception {
        String adminToken = loginAndGetToken("varisa@gmail.com", "cineflick123");
        String userToken = loginAndGetToken("alex@example.com", "cineflick123");
        String ffmpegBin = resolveTestFfmpegBinary();

        Path tempWork = Files.createTempDirectory("cineflick-e2e-");
        try {
            Path sample720p = tempWork.resolve("action-720p.mp4");
            Path dubbedAudio = tempWork.resolve("hindi-dub.mp3");

            // Synthesize real 720p MP4 with Telugu-tagged audio & real Hindi MP3 dubbed audio
            runTestProcess(List.of(
                    ffmpegBin, "-y",
                    "-f", "lavfi", "-i", "testsrc=duration=2:size=1280x720:rate=24",
                    "-f", "lavfi", "-i", "sine=frequency=440:duration=2",
                    "-c:v", "libx264", "-preset", "ultrafast", "-pix_fmt", "yuv420p",
                    "-c:a", "aac", "-metadata:s:a:0", "language=tel",
                    sample720p.toString()
            ));
            runTestProcess(List.of(
                    ffmpegBin, "-y",
                    "-f", "lavfi", "-i", "sine=frequency=660:duration=2",
                    "-c:a", "libmp3lame",
                    dubbedAudio.toString()
            ));

            MockMultipartFile videoPart = new MockMultipartFile(
                    "videoFile", "action-720p.mp4", "video/mp4", Files.readAllBytes(sample720p));
            MockMultipartFile posterPart = new MockMultipartFile(
                    "posterFile", "poster.png", "image/png", new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A});

            // Non-admin cannot upload
            mockMvc.perform(multipart("/api/admin/content/upload")
                            .file(videoPart)
                            .param("title", "Unauthorized Movie")
                            .header("Authorization", "Bearer " + userToken))
                    .andExpect(status().isForbidden());

            // Admin uploads 720p movie once
            MvcResult uploadRes = mockMvc.perform(multipart("/api/admin/content/upload")
                            .file(videoPart)
                            .file(posterPart)
                            .param("title", "Garuda Action")
                            .param("type", "Movie")
                            .param("genre", "Action")
                            .param("description", "FFmpeg transcoded HLS action feature")
                            .param("year", "2026")
                            .param("originalLanguage", "Telugu")
                            .param("rating", "8.6")
                            .param("published", "true")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.media.title").value("Garuda Action"))
                    .andExpect(jsonPath("$.originalLanguage").value("Telugu"))
                    .andReturn();

            Map<String, Object> uploadedMap = objectMapper.readValue(
                    uploadRes.getResponse().getContentAsString(),
                    new TypeReference<Map<String, Object>>() {});
            @SuppressWarnings("unchecked")
            Map<String, Object> uploadedMedia = (Map<String, Object>) uploadedMap.get("media");
            String mediaId = (String) uploadedMedia.get("id");

            // Poll until async FFmpeg processing reaches READY
            Map<String, Object> assets = awaitProcessingTerminalState(mediaId, adminToken);
            org.junit.jupiter.api.Assertions.assertEquals("READY", assets.get("processingStatus"));
            org.junit.jupiter.api.Assertions.assertEquals(1280, ((Number) assets.get("sourceWidth")).intValue());
            org.junit.jupiter.api.Assertions.assertEquals(720, ((Number) assets.get("sourceHeight")).intValue());
            org.junit.jupiter.api.Assertions.assertEquals("h264", assets.get("videoCodec"));
            org.junit.jupiter.api.Assertions.assertTrue((Boolean) assets.get("hlsAvailable"));

            // Verify NO upscaling above 720p (only 360p, 480p, 720p generated)
            mockMvc.perform(get("/api/admin/content/" + mediaId + "/media")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.qualities[*].qualityLabel", contains("360p", "480p", "720p")))
                    .andExpect(jsonPath("$.qualities[*].qualityLabel", not(hasItem("1080p"))))
                    .andExpect(jsonPath("$.qualities[*].qualityLabel", not(hasItem("2160p"))))
                    .andExpect(jsonPath("$.audioTracks[0].languageCode").value("te"));

            // Upload dubbed Hindi audio track
            MockMultipartFile audioPart = new MockMultipartFile(
                    "file", "hindi-dub.mp3", "audio/mpeg", Files.readAllBytes(dubbedAudio));
            mockMvc.perform(multipart("/api/admin/content/" + mediaId + "/audio")
                            .file(audioPart)
                            .param("languageCode", "hi")
                            .param("languageName", "Hindi")
                            .param("trackName", "Hindi Dubbed")
                            .param("defaultTrack", "false")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.audioTracks[*].trackName", hasItems("Telugu (Original)", "Hindi Dubbed")));

            // Upload .srt subtitle file -> converted cleanly to WebVTT
            String srtContent = "1\n00:00:00,000 --> 00:00:01,500\nనమస్కారం Cineflick\n";
            MockMultipartFile subPart = new MockMultipartFile(
                    "file", "telugu.srt", "text/plain", srtContent.getBytes(StandardCharsets.UTF_8));
            mockMvc.perform(multipart("/api/admin/content/" + mediaId + "/subtitles")
                            .file(subPart)
                            .param("languageCode", "te")
                            .param("languageName", "Telugu")
                            .param("displayName", "Telugu")
                            .param("defaultTrack", "true")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.subtitleTracks[0].displayName").value("Telugu"));

            // Unauthorized user cannot access private HLS files; authorized user can
            mockMvc.perform(get("/api/playback/" + mediaId + "/hls/master.m3u8"))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(get("/api/playback/" + mediaId + "/hls/../../secret")
                            .header("Authorization", "Bearer " + userToken))
                    .andExpect(status().is4xxClientError());

            mockMvc.perform(get("/api/playback/" + mediaId + "/stream")
                            .header("Authorization", "Bearer " + userToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.hlsAvailable").value(true))
                    .andExpect(jsonPath("$.availableQualities", contains("Auto", "360p", "480p", "720p")))
                    .andExpect(jsonPath("$.availableAudioLanguages", hasItems("Telugu (Original)", "Hindi Dubbed")))
                    .andExpect(jsonPath("$.availableSubtitles", hasItems("Off", "Telugu")));

            // Switch audio/quality/subtitles mid-stream
            mockMvc.perform(put("/api/playback/" + mediaId + "/tracks")
                            .header("Authorization", "Bearer " + userToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"profileId":"Person","quality":"480p","audio":"Hindi Dubbed","subs":"Telugu"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.selectedQuality").value("480p"))
                    .andExpect(jsonPath("$.selectedAudio").value("Hindi Dubbed"))
                    .andExpect(jsonPath("$.selectedSubtitles").value("Telugu"));

            // Verify generated HLS master playlist, rendition playlist, segment, and WebVTT subtitle
            mockMvc.perform(get("/api/playback/" + mediaId + "/hls/master.m3u8")
                            .header("Authorization", "Bearer " + userToken))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("#EXT-X-MEDIA:TYPE=AUDIO")))
                    .andExpect(content().string(containsString("#EXT-X-MEDIA:TYPE=SUBTITLES")))
                    .andExpect(content().string(containsString("RESOLUTION=1280x720")))
                    .andExpect(content().string(containsString("v_720p/index.m3u8")));

            mockMvc.perform(get("/api/playback/" + mediaId + "/hls/v_480p/index.m3u8")
                            .header("Authorization", "Bearer " + userToken))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("seg_000.ts")));

            mockMvc.perform(get("/api/playback/" + mediaId + "/hls/v_480p/seg_000.ts")
                            .header("Authorization", "Bearer " + userToken))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/playback/" + mediaId + "/subtitles.vtt").param("lang", "te"))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("WEBVTT")))
                    .andExpect(content().string(containsString("00:00:00.000 --> 00:00:01.500")));

            // Failed upload can be retried after replacing with valid video
            MockMultipartFile badVideo = new MockMultipartFile(
                    "videoFile", "corrupt.mp4", "video/mp4", "not-a-valid-video".getBytes(StandardCharsets.UTF_8));
            MvcResult badRes = mockMvc.perform(multipart("/api/admin/content/upload")
                            .file(badVideo)
                            .param("title", "Broken Upload")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isCreated())
                    .andReturn();
            @SuppressWarnings("unchecked")
            Map<String, Object> badMedia = (Map<String, Object>) objectMapper.readValue(
                    badRes.getResponse().getContentAsString(),
                    new TypeReference<Map<String, Object>>() {}).get("media");
            String badId = (String) badMedia.get("id");

            Map<String, Object> badAssets = awaitProcessingTerminalState(badId, adminToken);
            org.junit.jupiter.api.Assertions.assertEquals("FAILED", badAssets.get("processingStatus"));
            org.junit.jupiter.api.Assertions.assertNotNull(badAssets.get("processingError"));

            mockMvc.perform(multipart("/api/admin/content/" + badId + "/video")
                            .file(new MockMultipartFile("file", "fixed.mp4", "video/mp4", Files.readAllBytes(sample720p)))
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk());
            Map<String, Object> recoveredAssets = awaitProcessingTerminalState(badId, adminToken);
            org.junit.jupiter.api.Assertions.assertEquals("READY", recoveredAssets.get("processingStatus"));

            mockMvc.perform(post("/api/admin/content/" + badId + "/retry")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk());
            awaitProcessingTerminalState(badId, adminToken);

            // Cleanup created test movies & storage files
            mockMvc.perform(delete("/api/admin/content/" + mediaId).header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isNoContent());
            mockMvc.perform(delete("/api/admin/content/" + badId).header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isNoContent());
        } finally {
            org.springframework.util.FileSystemUtils.deleteRecursively(tempWork);
        }
    }

    private String loginAndGetToken(String email, String password) throws Exception {
        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn();
        Map<String, Object> map = objectMapper.readValue(
                loginRes.getResponse().getContentAsString(),
                new TypeReference<Map<String, Object>>() {});
        return (String) map.get("token");
    }

    private Map<String, Object> awaitProcessingTerminalState(String mediaId, String adminToken) throws Exception {
        long deadline = System.currentTimeMillis() + 60_000L;
        while (System.currentTimeMillis() < deadline) {
            MvcResult res = mockMvc.perform(get("/api/admin/content/" + mediaId + "/media")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk())
                    .andReturn();
            Map<String, Object> map = objectMapper.readValue(
                    res.getResponse().getContentAsString(),
                    new TypeReference<Map<String, Object>>() {});
            String status = String.valueOf(map.get("processingStatus"));
            if ("READY".equals(status) || "FAILED".equals(status)) {
                return map;
            }
            Thread.sleep(250);
        }
        throw new AssertionError("Timed out waiting for FFmpeg processing of " + mediaId);
    }

    private String resolveTestFfmpegBinary() {
        String localAppData = System.getenv("LOCALAPPDATA");
        if (localAppData != null) {
            Path wingetPkgs = Paths.get(localAppData, "Microsoft", "WinGet", "Packages");
            if (Files.isDirectory(wingetPkgs)) {
                try (var stream = Files.walk(wingetPkgs, 4)) {
                    Optional<Path> found = stream
                            .filter(p -> p.getFileName().toString().equalsIgnoreCase("ffmpeg.exe"))
                            .findFirst();
                    if (found.isPresent()) {
                        return found.get().toAbsolutePath().toString();
                    }
                } catch (Exception ignored) {
                    // fall back
                }
            }
        }
        return "ffmpeg";
    }

    private void runTestProcess(List<String> cmd) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);
        Process p = pb.start();
        String output = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        int code = p.waitFor();
        if (code != 0) {
            throw new IllegalStateException("Test process failed (" + code + "): " + output);
        }
    }
}
