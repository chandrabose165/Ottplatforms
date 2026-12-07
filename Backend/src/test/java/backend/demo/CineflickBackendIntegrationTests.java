package backend.demo;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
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

    @Autowired
    private backend.demo.config.JwtService jwtService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void emptyDatabaseReturnsEmptyModulesWithNoDemoContent() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/api/featured"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/catalog"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/movies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/series"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/games"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/live-tv/channels"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/sports/matches"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/kids/content"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/catalog/home"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.featuredTitles", hasSize(0)))
                .andExpect(jsonPath("$.catalog", hasSize(0)))
                .andExpect(jsonPath("$.subscriptionPlans", hasSize(3)));

        mockMvc.perform(get("/api/sports/external-status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cricketConfigured").value(false))
                .andExpect(jsonPath("$.footballConfigured").value(false));
    }

    @Test
    void authProfilesParentalPinLockAndSupportFlow() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());

        String email = "viewer_" + System.currentTimeMillis() + "@example.com";
        String token = registerUserAndGetToken("Viewer One", email, "password123");

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email").value(email));

        mockMvc.perform(post("/api/profiles")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"label":"CinemaFan","avatar":"🎬"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.label").value("CinemaFan"));

        // Enable Parental PIN initially (unlocked -> ok)
        mockMvc.perform(put("/api/kids/parental-controls")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"pinEnabled":true,"pinCode":"4321","maxAgeRating":"UA 13+","kidsModeLocked":false}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pinEnabled").value(true));

        // Modifying locked settings without currentPin is rejected (403 Forbidden)
        mockMvc.perform(put("/api/kids/parental-controls")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"pinEnabled":false,"maxAgeRating":"A"}
                                """))
                .andExpect(status().isForbidden());

        // With valid currentPin -> succeeds
        mockMvc.perform(put("/api/kids/parental-controls")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPin":"4321","maxAgeRating":"UA 7+","kidsModeLocked":false}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maxAgeRating").value("UA 7+"));

        mockMvc.perform(post("/api/support/tickets")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"category":"Playback","subject":"Stream buffering","message":"Details here"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.subject").value("Stream buffering"));

        // Real JJWT claims, signature tampering rejection, refresh rotation & logout revocation
        var parsedClaims = jwtService.parseVerifiedClaims(token).orElseThrow();
        assertEquals("cineflick-api", parsedClaims.getIssuer());
        assertNotNull(parsedClaims.getId());
        assertEquals(email, parsedClaims.get("email", String.class));

        String[] jwtParts = token.split("\\.");
        assertEquals(3, jwtParts.length);
        String tamperedToken = jwtParts[0] + "." + jwtParts[1] + ".tamperedsignature";
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + tamperedToken))
                .andExpect(status().isUnauthorized());

        MvcResult refreshRes = mockMvc.perform(post("/api/auth/refresh")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email").value(email))
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();
        String refreshedToken = (String) objectMapper.readValue(
                refreshRes.getResponse().getContentAsString(), new TypeReference<Map<String, Object>>() {}).get("token");
        assertNotEquals(token, refreshedToken);

        // Rotated old token is revoked; new refreshed token succeeds
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + refreshedToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email").value(email));

        // Logout revokes the refreshed token
        mockMvc.perform(post("/api/auth/logout").header("Authorization", "Bearer " + refreshedToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + refreshedToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void allSixModulesSeriesEpisodesLiveTvSportsGamesKidsAndSecurityFlow() throws Exception {
        String adminToken = loginAndGetToken("cineflix@gmail.com", "cineflick123");
        String userToken = registerUserAndGetToken("ModuleTester", "mods_" + System.currentTimeMillis() + "@example.com", "pass1234");
        String ffmpegBin = resolveTestFfmpegBinary();

        // Non-admin blocked from admin endpoints
        mockMvc.perform(get("/api/admin/content").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        // 1. MOVIES & KIDS & PARENTAL PROTECTION
        MvcResult kidsMovieRes = mockMvc.perform(post("/api/admin/content")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Jungle Wonder",
                                  "type": "Movie",
                                  "genre": "Animation",
                                  "year": 2025,
                                  "originalLanguage": "English",
                                  "languages": ["English", "Telugu"],
                                  "country": "India",
                                  "ageRating": "U",
                                  "kidsFriendly": true,
                                  "contentCategory": "Cartoons",
                                  "targetAgeGroup": "5-8",
                                  "published": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String kidsMovieId = (String) objectMapper.readValue(kidsMovieRes.getResponse().getContentAsString(), new TypeReference<Map<String, Object>>() {}).get("id");

        MvcResult adultMovieRes = mockMvc.perform(post("/api/admin/content")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Noir Secrets",
                                  "type": "Movie",
                                  "genre": "Thriller",
                                  "year": 2026,
                                  "originalLanguage": "English",
                                  "languages": ["English"],
                                  "ageRating": "A",
                                  "kidsFriendly": false,
                                  "published": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String adultMovieId = (String) objectMapper.readValue(adultMovieRes.getResponse().getContentAsString(), new TypeReference<Map<String, Object>>() {}).get("id");

        MvcResult draftMovieRes = mockMvc.perform(post("/api/admin/content")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Unpublished Draft", "type": "Movie", "genre": "Drama", "published": false}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String draftMovieId = (String) objectMapper.readValue(draftMovieRes.getResponse().getContentAsString(), new TypeReference<Map<String, Object>>() {}).get("id");

        // Published movies filtered by year & language; Draft excluded
        mockMvc.perform(get("/api/movies").param("year", "2025").param("language", "Telugu"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(kidsMovieId)))
                .andExpect(jsonPath("$[*].id", not(hasItem(draftMovieId))));

        // Kids profile sees Kids Adventure, never Adult A-rated Thriller, and playback of Adult movie is 403 Forbidden
        mockMvc.perform(get("/api/kids/content").param("category", "Cartoons").param("ageGroup", "5-8"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(kidsMovieId)))
                .andExpect(jsonPath("$[*].id", not(hasItem(adultMovieId))));

        mockMvc.perform(get("/api/playback/" + adultMovieId + "/stream")
                        .param("profileId", "Kids")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        // 2. SERIES -> SEASONS -> EPISODES + FFMPEG HLS + NEXT EPISODE
        MvcResult seriesRes = mockMvc.perform(post("/api/admin/content")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Orbital Unit", "type": "Series", "genre": "Sci-fi", "year": 2026, "seasons": 1, "published": true}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String seriesId = (String) objectMapper.readValue(seriesRes.getResponse().getContentAsString(), new TypeReference<Map<String, Object>>() {}).get("id");

        MvcResult seasonsRes = mockMvc.perform(get("/api/admin/series/" + seriesId + "/seasons")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andReturn();
        List<Map<String, Object>> seasonList = objectMapper.readValue(seasonsRes.getResponse().getContentAsString(), new TypeReference<>() {});
        Long seasonId = ((Number) seasonList.get(0).get("id")).longValue();

        Path tempWork = Files.createTempDirectory("cineflick-mods-");
        try {
            Path epVideo = tempWork.resolve("ep1-480p.mp4");
            runTestProcess(List.of(
                    ffmpegBin, "-y",
                    "-f", "lavfi", "-i", "testsrc=duration=2:size=854x480:rate=24",
                    "-f", "lavfi", "-i", "sine=frequency=440:duration=2",
                    "-c:v", "libx264", "-preset", "ultrafast", "-pix_fmt", "yuv420p",
                    "-c:a", "aac", epVideo.toString()
            ));

            MvcResult ep1Res = mockMvc.perform(multipart("/api/admin/seasons/" + seasonId + "/episodes")
                            .file(new MockMultipartFile("videoFile", "ep1.mp4", "video/mp4", Files.readAllBytes(epVideo)))
                            .param("episodeNumber", "1")
                            .param("title", "Launch Signal")
                            .param("published", "true")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isCreated())
                    .andReturn();
            Long ep1Id = ((Number) objectMapper.readValue(ep1Res.getResponse().getContentAsString(), new TypeReference<Map<String, Object>>() {}).get("id")).longValue();

            MvcResult ep2Res = mockMvc.perform(multipart("/api/admin/seasons/" + seasonId + "/episodes")
                            .param("episodeNumber", "2")
                            .param("title", "Docking Bay")
                            .param("published", "true")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isCreated())
                    .andReturn();
            Long ep2Id = ((Number) objectMapper.readValue(ep2Res.getResponse().getContentAsString(), new TypeReference<Map<String, Object>>() {}).get("id")).longValue();

            awaitEpisodeReady(ep1Id, adminToken);

            // Episode stream unauthenticated -> 401; authenticated -> returns HLS + nextEpisodeId
            mockMvc.perform(get("/api/episodes/" + ep1Id + "/stream"))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(get("/api/episodes/" + ep1Id + "/stream")
                            .header("Authorization", "Bearer " + userToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.hlsAvailable").value(true))
                    .andExpect(jsonPath("$.nextEpisodeId").value(ep2Id))
                    .andExpect(jsonPath("$.nextEpisodeTitle").value("Docking Bay"));

            mockMvc.perform(put("/api/episodes/" + ep1Id + "/progress")
                            .header("Authorization", "Bearer " + userToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"profileId":"Person","elapsedSeconds":40,"progress":60}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.progress").value(60));

            mockMvc.perform(get("/api/series/" + seriesId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.seasons[0].episodes", hasSize(2)));

            // 3. LIVE TV (protected streamUrl, EPG schedule)
            MvcResult chRes = mockMvc.perform(post("/api/admin/live-tv/channels")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "name": "Cineflick News 24",
                                      "category": "News",
                                      "language": "English",
                                      "streamFormat": "HLS",
                                      "streamUrl": "https://private-origin.example/live/secret-token/index.m3u8",
                                      "live": true,
                                      "published": true
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andReturn();
            Long chId = ((Number) objectMapper.readValue(chRes.getResponse().getContentAsString(), new TypeReference<Map<String, Object>>() {}).get("id")).longValue();

            mockMvc.perform(post("/api/admin/live-tv/channels/" + chId + "/programs")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title":"Evening Bulletin","startTime":"18:00","endTime":"19:00","currentProgram":true}
                                    """))
                    .andExpect(status().isCreated());

            // Public channel list has program schedule but NEVER exposes streamUrl
            mockMvc.perform(get("/api/live-tv/channels"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].currentProgram.title").value("Evening Bulletin"))
                    .andExpect(jsonPath("$[0].streamUrl").doesNotExist());

            mockMvc.perform(post("/api/live-tv/channels/" + chId + "/watch"))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(post("/api/live-tv/channels/" + chId + "/watch")
                            .header("Authorization", "Bearer " + userToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.streamUrl").value("https://private-origin.example/live/secret-token/index.m3u8"));

            // 4. SPORTS (Tournaments, Teams, Matches, Highlights HLS, Honest unconfigured sync)
            mockMvc.perform(post("/api/admin/sports/tournaments")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"name":"World Test Cup","sport":"Cricket","season":"2026"}
                                    """))
                    .andExpect(status().isCreated());

            mockMvc.perform(post("/api/admin/sports/teams")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"name":"India","shortName":"IND","sport":"Cricket"}
                                    """))
                    .andExpect(status().isCreated());

            MvcResult matchRes = mockMvc.perform(post("/api/admin/sports/matches")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "title": "IND vs AUS Final",
                                      "sport": "Cricket",
                                      "league": "World Test Cup",
                                      "teams": "India vs Australia",
                                      "status": "Live",
                                      "scheduleTime": "Today 14:00",
                                      "venue": "Hyderabad",
                                      "scoreSummary": "IND 210/3",
                                      "streamUrl": "https://sports-origin.example/live.m3u8",
                                      "published": true
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andReturn();
            String matchId = (String) objectMapper.readValue(matchRes.getResponse().getContentAsString(), new TypeReference<Map<String, Object>>() {}).get("id");

            mockMvc.perform(get("/api/sports/matches").param("sport", "Cricket"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].id").value(matchId))
                    .andExpect(jsonPath("$[0].streamUrl").doesNotExist());

            mockMvc.perform(get("/api/sports/matches/" + matchId + "/stream"))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(get("/api/sports/matches/" + matchId + "/stream")
                            .header("Authorization", "Bearer " + userToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.hasLiveStream").value(true));

            // External sync without keys must fail honestly rather than returning fake scores
            mockMvc.perform(post("/api/admin/sports/sync").header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isBadRequest());

            // 5. GAMES (Only playable launchUrl games shown, launch tracks GameHistory, unavailable returns 400)
            MvcResult playableGameRes = mockMvc.perform(post("/api/admin/games")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "title": "Star Runner",
                                      "category": "Action",
                                      "description": "Fast arcade runner",
                                      "launchUrl": "https://games.cineflick.example/star-runner",
                                      "available": true,
                                      "published": true
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andReturn();
            String playableGameId = (String) objectMapper.readValue(playableGameRes.getResponse().getContentAsString(), new TypeReference<Map<String, Object>>() {}).get("id");

            MvcResult unavailGameRes = mockMvc.perform(post("/api/admin/games")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "title": "Offline Maintenance Game",
                                      "category": "Puzzle",
                                      "description": "Under maintenance",
                                      "launchUrl": "https://games.cineflick.example/offline",
                                      "available": false,
                                      "published": true
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andReturn();
            String unavailGameId = (String) objectMapper.readValue(unavailGameRes.getResponse().getContentAsString(), new TypeReference<Map<String, Object>>() {}).get("id");

            mockMvc.perform(post("/api/games/" + playableGameId + "/launch").header("Authorization", "Bearer " + userToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.launchUrl").value("https://games.cineflick.example/star-runner"));

            mockMvc.perform(get("/api/games/history").header("Authorization", "Bearer " + userToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].gameId").value(playableGameId))
                    .andExpect(jsonPath("$[0].playCount").value(1));

            mockMvc.perform(post("/api/games/" + unavailGameId + "/launch"))
                    .andExpect(status().isBadRequest());

            // 6. HOME BANNER: recent additions across all 6 modules (max 2 per module)
            MvcResult m2Res = mockMvc.perform(post("/api/admin/content")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "Action Two", "type": "Movie", "genre": "Action", "published": true}
                                    """))
                    .andExpect(status().isCreated())
                    .andReturn();
            String m2Id = (String) objectMapper.readValue(m2Res.getResponse().getContentAsString(), new TypeReference<Map<String, Object>>() {}).get("id");

            MvcResult m3Res = mockMvc.perform(post("/api/admin/content")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "Action Three", "type": "Movie", "genre": "Action", "published": true}
                                    """))
                    .andExpect(status().isCreated())
                    .andReturn();
            String m3Id = (String) objectMapper.readValue(m3Res.getResponse().getContentAsString(), new TypeReference<Map<String, Object>>() {}).get("id");

            mockMvc.perform(get("/api/featured"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].id", hasItems(m3Id, m2Id, seriesId, "live-" + chId, matchId, playableGameId, kidsMovieId)))
                    .andExpect(jsonPath("$[*].id", not(hasItem(adultMovieId))))
                    .andExpect(jsonPath("$[*].type", hasItems("Movie", "Series", "Live TV", "Sports", "Games")));

            // Cleanup created test resources
            mockMvc.perform(delete("/api/admin/content/" + m2Id).header("Authorization", "Bearer " + adminToken)).andExpect(status().isNoContent());
            mockMvc.perform(delete("/api/admin/content/" + m3Id).header("Authorization", "Bearer " + adminToken)).andExpect(status().isNoContent());
            mockMvc.perform(delete("/api/admin/games/" + playableGameId).header("Authorization", "Bearer " + adminToken)).andExpect(status().isNoContent());
            mockMvc.perform(delete("/api/admin/games/" + unavailGameId).header("Authorization", "Bearer " + adminToken)).andExpect(status().isNoContent());
            mockMvc.perform(delete("/api/admin/sports/matches/" + matchId).header("Authorization", "Bearer " + adminToken)).andExpect(status().isNoContent());
            mockMvc.perform(delete("/api/admin/live-tv/channels/" + chId).header("Authorization", "Bearer " + adminToken)).andExpect(status().isNoContent());
            mockMvc.perform(delete("/api/admin/content/" + seriesId).header("Authorization", "Bearer " + adminToken)).andExpect(status().isNoContent());
            mockMvc.perform(delete("/api/admin/content/" + kidsMovieId).header("Authorization", "Bearer " + adminToken)).andExpect(status().isNoContent());
            mockMvc.perform(delete("/api/admin/content/" + adultMovieId).header("Authorization", "Bearer " + adminToken)).andExpect(status().isNoContent());
            mockMvc.perform(delete("/api/admin/content/" + draftMovieId).header("Authorization", "Bearer " + adminToken)).andExpect(status().isNoContent());
        } finally {
            org.springframework.util.FileSystemUtils.deleteRecursively(tempWork);
        }
    }

    @Test
    void movieUploadFfmpegTranscodingAudioSubtitlesAndHlsStreamingFlow() throws Exception {
        String adminToken = loginAndGetToken("cineflix@gmail.com", "cineflick123");
        String userToken = registerUserAndGetToken("HlsViewer", "hls_" + System.currentTimeMillis() + "@example.com", "pass1234");
        String ffmpegBin = resolveTestFfmpegBinary();

        Path tempWork = Files.createTempDirectory("cineflick-e2e-");
        try {
            Path sample720p = tempWork.resolve("action-720p.mp4");
            Path dubbedAudio = tempWork.resolve("hindi-dub.mp3");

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

            mockMvc.perform(multipart("/api/admin/content/upload")
                            .file(videoPart)
                            .param("title", "Unauthorized Movie")
                            .header("Authorization", "Bearer " + userToken))
                    .andExpect(status().isForbidden());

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
                            .param("country", "India")
                            .param("ageRating", "UA 13+")
                            .param("published", "true")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.media.title").value("Garuda Action"))
                    .andReturn();

            Map<String, Object> uploadedMap = objectMapper.readValue(
                    uploadRes.getResponse().getContentAsString(),
                    new TypeReference<Map<String, Object>>() {});
            @SuppressWarnings("unchecked")
            Map<String, Object> uploadedMedia = (Map<String, Object>) uploadedMap.get("media");
            String mediaId = (String) uploadedMedia.get("id");

            Map<String, Object> assets = awaitProcessingTerminalState(mediaId, adminToken);
            org.junit.jupiter.api.Assertions.assertEquals("READY", assets.get("processingStatus"));
            org.junit.jupiter.api.Assertions.assertEquals(1280, ((Number) assets.get("sourceWidth")).intValue());
            org.junit.jupiter.api.Assertions.assertEquals(720, ((Number) assets.get("sourceHeight")).intValue());
            org.junit.jupiter.api.Assertions.assertTrue((Boolean) assets.get("hlsAvailable"));

            // No upscaling above 720p + thumbnail frame auto-extracted
            mockMvc.perform(get("/api/admin/content/" + mediaId + "/media")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.qualities[*].qualityLabel", contains("240p", "360p", "480p", "720p")))
                    .andExpect(jsonPath("$.qualities[*].qualityLabel", not(hasItem("1080p"))))
                    .andExpect(jsonPath("$.media.thumbnailUrl", containsString("/poster/thumb.jpg")));

            mockMvc.perform(get("/api/media-assets/" + mediaId + "/poster/thumb.jpg"))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/media-assets/" + mediaId + "/preview/guest_preview.mp4"))
                    .andExpect(status().isOk());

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

            mockMvc.perform(get("/api/playback/" + mediaId + "/hls/master.m3u8"))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(get("/api/playback/" + mediaId + "/hls/master.m3u8")
                            .header("Authorization", "Bearer " + userToken))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("RESOLUTION=1280x720")));

            mockMvc.perform(get("/api/playback/" + mediaId + "/subtitles.vtt").param("lang", "te"))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("WEBVTT")));

            mockMvc.perform(delete("/api/admin/content/" + mediaId).header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isNoContent());
        } finally {
            org.springframework.util.FileSystemUtils.deleteRecursively(tempWork);
        }
    }

    @Test
    void scheduledPublishAtHidesContentUntilReleaseTimeAndHonorsFreeVsSubscriptionTier() throws Exception {
        String adminToken = loginAndGetToken("cineflix@gmail.com", "cineflick123");
        String userToken = registerUserAndGetToken(
                "Viewer User", "viewer.schedule@cineflick.com", "Viewer@123");

        String futureIso = java.time.Instant.now().plusSeconds(3600).toString();
        MvcResult createScheduled = mockMvc.perform(multipart("/api/admin/content/upload")
                        .param("title", "Scheduled Future Release")
                        .param("type", "Movie")
                        .param("genre", "Action")
                        .param("published", "true")
                        .param("accessTier", "FREE")
                        .param("publishAt", futureIso)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.media.title").value("Scheduled Future Release"))
                .andReturn();

        Map<String, Object> createdMap = objectMapper.readValue(
                createScheduled.getResponse().getContentAsString(),
                new TypeReference<Map<String, Object>>() {});
        @SuppressWarnings("unchecked")
        Map<String, Object> mediaObj = (Map<String, Object>) createdMap.get("media");
        String scheduledId = (String) mediaObj.get("id");

        // Admin sees scheduled content in admin workspace
        mockMvc.perform(get("/api/admin/content")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(scheduledId)));

        // Non-admin users cannot see or access it before publishAt
        mockMvc.perform(get("/api/catalog")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", not(hasItem(scheduledId))));
        mockMvc.perform(get("/api/catalog/" + scheduledId)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/playback/" + scheduledId + "/stream")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isNotFound());

        // Move publishAt to the past and keep FREE (Unsubscription) -> visible and freely accessible to every user
        String pastIso = java.time.Instant.now().minusSeconds(60).toString();
        mockMvc.perform(put("/api/admin/content/" + scheduledId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"published":true,"publishAt":"%s","accessTier":"FREE"}
                                """.formatted(pastIso)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/catalog/" + scheduledId)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessTier").value("FREE"));
        mockMvc.perform(get("/api/playback/" + scheduledId + "/stream")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessGranted").value(true))
                .andExpect(jsonPath("$.requiresPayment").value(false));

        // Switch to PREMIUM (Subscription) -> unsubscribed user requires subscription to watch
        mockMvc.perform(put("/api/admin/content/" + scheduledId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accessTier":"PREMIUM"}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/payments/entitlements/" + scheduledId)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entitled").value(false));
        mockMvc.perform(get("/api/playback/" + scheduledId + "/stream")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessGranted").value(false))
                .andExpect(jsonPath("$.requiresPayment").value(true));

        // Set Availability ending (availableUntil) to the past -> hidden from every user while still visible to admin
        String endedIso = java.time.Instant.now().minusSeconds(10).toString();
        mockMvc.perform(put("/api/admin/content/" + scheduledId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"availableUntil":"%s"}
                                """.formatted(endedIso)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.media.availableUntil").isNotEmpty());

        mockMvc.perform(get("/api/admin/content")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(scheduledId)));
        mockMvc.perform(get("/api/catalog")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", not(hasItem(scheduledId))));
        mockMvc.perform(get("/api/catalog/" + scheduledId)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/playback/" + scheduledId + "/stream")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/admin/content/" + scheduledId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
    }

    @Test
    void playerEnhancementsExposeSkipTimestampsNextEpisodeMetaRangeHeadersAndDeduplicateContinueWatching() throws Exception {
        String adminToken = loginAndGetToken("cineflix@gmail.com", "cineflick123");
        String userToken = registerUserAndGetToken(
                "Player Tester", "player.tester@cineflick.com", "Player@123");

        // Create Free series with 2 episodes and skip timestamps on Ep 1
        MvcResult createSeries = mockMvc.perform(multipart("/api/admin/content/upload")
                        .param("title", "Skip & Next Series")
                        .param("type", "Series")
                        .param("genre", "Thriller")
                        .param("published", "true")
                        .param("accessTier", "FREE")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> createdMap = objectMapper.readValue(
                createSeries.getResponse().getContentAsString(),
                new TypeReference<Map<String, Object>>() {});
        @SuppressWarnings("unchecked")
        String seriesId = (String) ((Map<String, Object>) createdMap.get("media")).get("id");

        MvcResult seasonsRes = mockMvc.perform(get("/api/admin/series/" + seriesId + "/seasons")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        List<Map<String, Object>> seasons = objectMapper.readValue(
                seasonsRes.getResponse().getContentAsString(),
                new TypeReference<List<Map<String, Object>>>() {});
        Long seasonId = ((Number) seasons.get(0).get("id")).longValue();

        MvcResult ep1Res = mockMvc.perform(multipart("/api/admin/seasons/" + seasonId + "/episodes")
                        .param("episodeNumber", "1")
                        .param("title", "Pilot Episode")
                        .param("published", "true")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isCreated())
                .andReturn();
        Long ep1Id = ((Number) objectMapper.readValue(
                ep1Res.getResponse().getContentAsString(),
                new TypeReference<Map<String, Object>>() {}).get("id")).longValue();

        byte[] dummyPoster = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile ep2Thumb = new MockMultipartFile("thumbnailFile", "ep2.jpg", "image/jpeg", dummyPoster);
        MvcResult ep2Res = mockMvc.perform(multipart("/api/admin/seasons/" + seasonId + "/episodes")
                        .file(ep2Thumb)
                        .param("episodeNumber", "2")
                        .param("title", "Second Episode")
                        .param("published", "true")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> ep2Map = objectMapper.readValue(
                ep2Res.getResponse().getContentAsString(),
                new TypeReference<Map<String, Object>>() {});
        String ep2ThumbUrl = (String) ep2Map.get("thumbnailUrl");

        // Configure intro/recap/credits timestamps on Episode 1
        mockMvc.perform(put("/api/admin/episodes/" + ep1Id)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"introStartSeconds":15,"introEndSeconds":60,"recapStartSeconds":0,"recapEndSeconds":15,"creditsStartSeconds":2400}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.introStartSeconds").value(15))
                .andExpect(jsonPath("$.introEndSeconds").value(60));

        // Verify episode stream includes skip timestamps + next episode metadata & persists track selection
        mockMvc.perform(put("/api/episodes/" + ep1Id + "/tracks")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"profileId":"Person","quality":"Auto","audio":"English","subs":"Off"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.introStartSeconds").value(15))
                .andExpect(jsonPath("$.introEndSeconds").value(60))
                .andExpect(jsonPath("$.recapStartSeconds").value(0))
                .andExpect(jsonPath("$.recapEndSeconds").value(15))
                .andExpect(jsonPath("$.creditsStartSeconds").value(2400))
                .andExpect(jsonPath("$.nextEpisodeTitle").value("Second Episode"))
                .andExpect(jsonPath("$.nextEpisodeThumbnailUrl").value(ep2ThumbUrl))
                .andExpect(jsonPath("$.nextEpisodeDuration").value("45 min"));

        // Verify Range requests on media asset endpoint return 206 Partial Content with Accept-Ranges
        mockMvc.perform(get(ep2ThumbUrl)
                        .header("Range", "bytes=0-9"))
                .andExpect(status().isPartialContent())
                .andExpect(header().string("Accept-Ranges", "bytes"));

        // Verify Continue Watching saves & updates a single record (no duplicates across repeated updates)
        mockMvc.perform(put("/api/playback/" + seriesId + "/progress")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"profileId":"Person","elapsedSeconds":120,"progress":15}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elapsedSeconds").value(120));
        mockMvc.perform(put("/api/playback/" + seriesId + "/progress")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"profileId":"Person","elapsedSeconds":340,"progress":42}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elapsedSeconds").value(340));

        mockMvc.perform(get("/api/history").param("profileId", "Person")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.media.id=='" + seriesId + "')].elapsedSeconds", hasSize(1)))
                .andExpect(jsonPath("$[?(@.media.id=='" + seriesId + "')].elapsedSeconds", hasItem(340)));

        mockMvc.perform(delete("/api/admin/content/" + seriesId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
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

    private String registerUserAndGetToken(String name, String email, String password) throws Exception {
        MvcResult regResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "%s",
                                  "email": "%s",
                                  "password": "%s",
                                  "confirm": "%s",
                                  "agreed": true
                                }
                                """.formatted(name, email, password, password)))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> regMap = objectMapper.readValue(
                regResult.getResponse().getContentAsString(),
                new TypeReference<Map<String, Object>>() {});
        return (String) regMap.get("token");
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

    private void awaitEpisodeReady(Long epId, String adminToken) throws Exception {
        long deadline = System.currentTimeMillis() + 60_000L;
        while (System.currentTimeMillis() < deadline) {
            MvcResult res = mockMvc.perform(get("/api/admin/episodes/" + epId)
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk())
                    .andReturn();
            Map<String, Object> map = objectMapper.readValue(
                    res.getResponse().getContentAsString(),
                    new TypeReference<Map<String, Object>>() {});
            String status = String.valueOf(map.get("processingStatus"));
            if ("READY".equals(status) || "FAILED".equals(status)) {
                org.junit.jupiter.api.Assertions.assertEquals("READY", status);
                return;
            }
            Thread.sleep(250);
        }
        throw new AssertionError("Timed out waiting for FFmpeg processing of episode " + epId);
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
