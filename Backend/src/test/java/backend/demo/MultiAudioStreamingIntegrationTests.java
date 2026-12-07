package backend.demo;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import backend.demo.entity.MediaItem;
import backend.demo.repository.MediaItemRepository;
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
class MultiAudioStreamingIntegrationTests {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MediaItemRepository mediaRepo;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void multiAudioHlsManifestPreferencesPrecedenceValidationAndSecurityFlow() throws Exception {
        String adminToken = loginAndGetToken("cineflix@gmail.com", "cineflick123");
        String userToken = registerUserAndGetToken(
                "MultiAudio Viewer", "multiaudio_" + System.currentTimeMillis() + "@example.com", "Viewer@123");
        String ffmpegBin = resolveTestFfmpegBinary();

        // Unauthenticated playback preferences must be rejected (401)
        mockMvc.perform(get("/api/users/me/playback-preferences"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/users/me/playback-preferences")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"audioLanguage":"hi","subtitleLanguage":"en"}
                                """))
                .andExpect(status().isUnauthorized());

        Path tempWork = Files.createTempDirectory("cineflick-multiaudio-");
        try {
            Path movieTeVideo = tempWork.resolve("movie-te.mp4");
            Path movieTaVideo = tempWork.resolve("movie-ta.mp4");
            Path hindiAac = tempWork.resolve("hindi.m4a");
            Path tamilMp3 = tempWork.resolve("tamil.mp3");
            Path malayalamMp3 = tempWork.resolve("malayalam.mp3");
            Path kannadaMp3 = tempWork.resolve("kannada.mp3");
            Path englishMp3 = tempWork.resolve("english.mp3");

            runTestProcess(List.of(
                    ffmpegBin, "-y",
                    "-f", "lavfi", "-i", "testsrc=duration=2:size=854x480:rate=24",
                    "-f", "lavfi", "-i", "sine=frequency=440:duration=2",
                    "-c:v", "libx264", "-preset", "ultrafast", "-pix_fmt", "yuv420p",
                    "-c:a", "aac", "-ar", "48000", "-ac", "2", "-metadata:s:a:0", "language=tel",
                    movieTeVideo.toString()
            ));
            runTestProcess(List.of(
                    ffmpegBin, "-y",
                    "-f", "lavfi", "-i", "testsrc=duration=2:size=640x360:rate=24",
                    "-f", "lavfi", "-i", "sine=frequency=520:duration=2",
                    "-c:v", "libx264", "-preset", "ultrafast", "-pix_fmt", "yuv420p",
                    "-c:a", "aac", "-ar", "48000", "-ac", "2", "-metadata:s:a:0", "language=tam",
                    movieTaVideo.toString()
            ));
            // Compatible AAC 48kHz stereo (copy-eligible) + MP3 tracks for transcode path
            runTestProcess(List.of(
                    ffmpegBin, "-y", "-f", "lavfi", "-i", "sine=frequency=600:duration=2",
                    "-c:a", "aac", "-b:a", "128k", "-ar", "48000", "-ac", "2", hindiAac.toString()
            ));
            runTestProcess(List.of(
                    ffmpegBin, "-y", "-f", "lavfi", "-i", "sine=frequency=660:duration=2",
                    "-c:a", "libmp3lame", tamilMp3.toString()
            ));
            runTestProcess(List.of(
                    ffmpegBin, "-y", "-f", "lavfi", "-i", "sine=frequency=720:duration=2",
                    "-c:a", "libmp3lame", malayalamMp3.toString()
            ));
            runTestProcess(List.of(
                    ffmpegBin, "-y", "-f", "lavfi", "-i", "sine=frequency=780:duration=2",
                    "-c:a", "libmp3lame", kannadaMp3.toString()
            ));
            runTestProcess(List.of(
                    ffmpegBin, "-y", "-f", "lavfi", "-i", "sine=frequency=840:duration=2",
                    "-c:a", "libmp3lame", englishMp3.toString()
            ));

            // 1. Upload Movie A (FREE, Telugu original)
            MvcResult movieARes = mockMvc.perform(multipart("/api/admin/content/upload")
                            .file(new MockMultipartFile("videoFile", "movie-te.mp4", "video/mp4", Files.readAllBytes(movieTeVideo)))
                            .param("title", "Devara Chronicles")
                            .param("type", "Movie")
                            .param("genre", "Action")
                            .param("originalLanguage", "Telugu")
                            .param("accessTier", "FREE")
                            .param("published", "true")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isCreated())
                    .andReturn();
            String movieAId = extractMediaId(movieARes);
            awaitProcessingTerminalState(movieAId, adminToken);

            // Upload all 5 additional dubbed languages: hi, ta, ml, kn, en
            uploadAudioAndAwaitReady(movieAId, adminToken, "hindi.m4a", "audio/mp4", Files.readAllBytes(hindiAac), "hi", "Hindi", "Hindi");
            uploadAudioAndAwaitReady(movieAId, adminToken, "tamil.mp3", "audio/mpeg", Files.readAllBytes(tamilMp3), "ta", "Tamil", "Tamil");
            uploadAudioAndAwaitReady(movieAId, adminToken, "malayalam.mp3", "audio/mpeg", Files.readAllBytes(malayalamMp3), "ml", "Malayalam", "Malayalam");
            uploadAudioAndAwaitReady(movieAId, adminToken, "kannada.mp3", "audio/mpeg", Files.readAllBytes(kannadaMp3), "kn", "Kannada", "Kannada");
            uploadAudioAndAwaitReady(movieAId, adminToken, "english.mp3", "audio/mpeg", Files.readAllBytes(englishMp3), "en", "English", "English");

            // Duplicate active language upload without replace=true must fail with 409 Conflict
            mockMvc.perform(multipart("/api/admin/content/" + movieAId + "/audio")
                            .file(new MockMultipartFile("file", "hindi-dup.m4a", "audio/mp4", Files.readAllBytes(hindiAac)))
                            .param("languageCode", "hi")
                            .param("languageName", "Hindi")
                            .param("trackName", "Hindi")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isConflict());

            // Corrupted audio upload must fail with 400 Bad Request and not pollute audio tracks
            mockMvc.perform(multipart("/api/admin/content/" + movieAId + "/audio")
                            .file(new MockMultipartFile("file", "corrupt.mp3", "audio/mpeg", "not-real-audio-data".getBytes(StandardCharsets.UTF_8)))
                            .param("languageCode", "fr")
                            .param("languageName", "French")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isBadRequest());

            // Upload English subtitle track
            String vtt = "WEBVTT\n\n00:00:00.000 --> 00:00:01.800\nWelcome to Cineflick\n";
            mockMvc.perform(multipart("/api/admin/content/" + movieAId + "/subtitles")
                            .file(new MockMultipartFile("file", "en.vtt", "text/vtt", vtt.getBytes(StandardCharsets.UTF_8)))
                            .param("languageCode", "en")
                            .param("languageName", "English")
                            .param("displayName", "English")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isCreated());

            // Verify GET /api/movies/{movieId}/audio-tracks returns all 6 real processed languages
            mockMvc.perform(get("/api/movies/" + movieAId + "/audio-tracks"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.movieId").value(movieAId))
                    .andExpect(jsonPath("$.defaultLanguageCode").value("te"))
                    .andExpect(jsonPath("$.audioTracks", hasSize(6)))
                    .andExpect(jsonPath("$.audioTracks[*].languageCode", containsInAnyOrder("te", "hi", "ta", "ml", "kn", "en")))
                    .andExpect(jsonPath("$.audioTracks[*].available", everyItem(is(true))));

            // Verify GET /api/movies/{movieId}/subtitles returns English subtitle
            mockMvc.perform(get("/api/movies/" + movieAId + "/subtitles"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.subtitleTracks", hasSize(1)))
                    .andExpect(jsonPath("$.subtitleTracks[0].languageCode").value("en"));

            // Verify master.m3u8 contains all 6 EXT-X-MEDIA audio renditions + EXT-X-STREAM-INF
            MvcResult masterRes = mockMvc.perform(get("/api/playback/" + movieAId + "/hls/master.m3u8")
                            .header("Authorization", "Bearer " + userToken))
                    .andExpect(status().isOk())
                    .andReturn();
            String masterBody = masterRes.getResponse().getContentAsString();
            assertTrue(masterBody.contains("#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID=\"audio-group\""));
            assertTrue(masterBody.contains("LANGUAGE=\"te\""));
            assertTrue(masterBody.contains("LANGUAGE=\"hi\""));
            assertTrue(masterBody.contains("LANGUAGE=\"ta\""));
            assertTrue(masterBody.contains("LANGUAGE=\"ml\""));
            assertTrue(masterBody.contains("LANGUAGE=\"kn\""));
            assertTrue(masterBody.contains("LANGUAGE=\"en\""));
            assertTrue(masterBody.contains("AUDIO=\"audio-group\""));

            // Verify path traversal protection on HLS asset endpoint
            mockMvc.perform(get("/api/playback/" + movieAId + "/hls/..%2Fsource%2Foriginal.mp4")
                            .header("Authorization", "Bearer " + userToken))
                    .andExpect(status().isBadRequest());

            // Verify GET /api/movies/{movieId}/stream defaults to Telugu (te) initially
            mockMvc.perform(get("/api/movies/" + movieAId + "/stream")
                            .header("Authorization", "Bearer " + userToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.hlsAvailable").value(true))
                    .andExpect(jsonPath("$.selectedAudioCode").value("te"))
                    .andExpect(jsonPath("$.audioTracks", hasSize(6)));

            // Enable English subtitles first, then switch audio to Hindi -> subtitles must remain English!
            mockMvc.perform(put("/api/playback/" + movieAId + "/tracks")
                            .header("Authorization", "Bearer " + userToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"profileId":"Person","subs":"English"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.selectedSubtitles").value("English"));

            mockMvc.perform(put("/api/playback/" + movieAId + "/tracks")
                            .header("Authorization", "Bearer " + userToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"profileId":"Person","audio":"hi"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.selectedAudioCode").value("hi"))
                    .andExpect(jsonPath("$.selectedSubtitles").value("English"));

            // Unavailable audio track request returns 404
            mockMvc.perform(put("/api/playback/" + movieAId + "/tracks")
                            .header("Authorization", "Bearer " + userToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"profileId":"Person","audio":"de"}
                                    """))
                    .andExpect(status().isNotFound());

            // Verify account-level playback preference updated to hi / en
            mockMvc.perform(get("/api/users/me/playback-preferences")
                            .header("Authorization", "Bearer " + userToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.audioLanguage").value("hi"))
                    .andExpect(jsonPath("$.subtitleLanguage").value("en"));

            // 2. Upload Movie B (supports Telugu + Hindi, default Telugu) -> user with 'hi' preference gets Hindi automatically!
            MvcResult movieBRes = mockMvc.perform(multipart("/api/admin/content/upload")
                            .file(new MockMultipartFile("videoFile", "movie-b.mp4", "video/mp4", Files.readAllBytes(movieTeVideo)))
                            .param("title", "Kalki Sequel")
                            .param("type", "Movie")
                            .param("genre", "Sci-fi")
                            .param("originalLanguage", "Telugu")
                            .param("accessTier", "FREE")
                            .param("published", "true")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isCreated())
                    .andReturn();
            String movieBId = extractMediaId(movieBRes);
            awaitProcessingTerminalState(movieBId, adminToken);
            uploadAudioAndAwaitReady(movieBId, adminToken, "hindi-b.m4a", "audio/mp4", Files.readAllBytes(hindiAac), "hi", "Hindi", "Hindi");

            mockMvc.perform(get("/api/movies/" + movieBId + "/stream")
                            .header("Authorization", "Bearer " + userToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.selectedAudioCode").value("hi"));

            // 3. Upload Movie C (PREMIUM, Tamil only - NO Hindi!) -> fallback to Tamil default; unsubscribed user gets requiresPayment=true and 403 on HLS
            MvcResult movieCRes = mockMvc.perform(multipart("/api/admin/content/upload")
                            .file(new MockMultipartFile("videoFile", "movie-c.mp4", "video/mp4", Files.readAllBytes(movieTaVideo)))
                            .param("title", "Vikram Vault")
                            .param("type", "Movie")
                            .param("genre", "Thriller")
                            .param("originalLanguage", "Tamil")
                            .param("accessTier", "PREMIUM")
                            .param("published", "true")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isCreated())
                    .andReturn();
            String movieCId = extractMediaId(movieCRes);
            awaitProcessingTerminalState(movieCId, adminToken);

            mockMvc.perform(get("/api/movies/" + movieCId + "/stream")
                            .header("Authorization", "Bearer " + userToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.selectedAudioCode").value("ta"))
                    .andExpect(jsonPath("$.requiresPayment").value(true))
                    .andExpect(jsonPath("$.hlsAvailable").value(false));

            mockMvc.perform(get("/api/playback/" + movieCId + "/hls/master.m3u8")
                            .header("Authorization", "Bearer " + userToken))
                    .andExpect(status().isForbidden());

            // 4. Explicit preference update via PUT /api/users/me/playback-preferences
            mockMvc.perform(put("/api/users/me/playback-preferences")
                            .header("Authorization", "Bearer " + userToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"audioLanguage":"ta","subtitleLanguage":"off"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.audioLanguage").value("ta"))
                    .andExpect(jsonPath("$.subtitleLanguage").value("off"));

            // Movie A still remembers user's movie-specific Hindi selection (movie-specific > account-level)!
            mockMvc.perform(get("/api/movies/" + movieAId + "/stream")
                            .header("Authorization", "Bearer " + userToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.selectedAudioCode").value("hi"));

            // 5. Verify /api/admin/movies/{movieId}/audio-tracks endpoints (security, status, replace, delete preserves movie)
            mockMvc.perform(get("/api/admin/movies/" + movieAId + "/audio-tracks")
                            .header("Authorization", "Bearer " + userToken))
                    .andExpect(status().isForbidden());

            MvcResult adminTracksRes = mockMvc.perform(get("/api/admin/movies/" + movieAId + "/audio-tracks/status")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.movieId").value(movieAId))
                    .andExpect(jsonPath("$.readyCount").value(6))
                    .andExpect(jsonPath("$.failedCount").value(0))
                    .andReturn();
            Map<String, Object> statusBody = objectMapper.readValue(
                    adminTracksRes.getResponse().getContentAsString(),
                    new TypeReference<Map<String, Object>>() {});
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> trackList = (List<Map<String, Object>>) statusBody.get("tracks");
            Long hindiTrackId = trackList.stream()
                    .filter(t -> "hi".equalsIgnoreCase(String.valueOf(t.get("languageCode"))))
                    .map(t -> ((Number) t.get("id")).longValue())
                    .findFirst()
                    .orElseThrow();

            // Replace Hindi audio via PUT /api/admin/movies/{movieId}/audio-tracks/{trackId}
            mockMvc.perform(multipart("/api/admin/movies/" + movieAId + "/audio-tracks/" + hindiTrackId)
                            .file(new MockMultipartFile("file", "hindi-v2.m4a", "audio/mp4", Files.readAllBytes(hindiAac)))
                            .param("trackName", "Hindi Remastered")
                            .with(req -> {
                                req.setMethod("PUT");
                                return req;
                            })
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk());

            awaitAudioTrackReady(movieAId, hindiTrackId, adminToken);

            // Delete Kannada track via DELETE /api/admin/movies/{movieId}/audio-tracks/{trackId} and verify original movie + remaining 5 tracks remain playable!
            Long kannadaTrackId = trackList.stream()
                    .filter(t -> "kn".equalsIgnoreCase(String.valueOf(t.get("languageCode"))))
                    .map(t -> ((Number) t.get("id")).longValue())
                    .findFirst()
                    .orElseThrow();
            mockMvc.perform(delete("/api/admin/movies/" + movieAId + "/audio-tracks/" + kannadaTrackId)
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isNoContent());

            mockMvc.perform(get("/api/movies/" + movieAId + "/audio-tracks"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.audioTracks", hasSize(5)))
                    .andExpect(jsonPath("$.audioTracks[*].languageCode", not(hasItem("kn"))));

            mockMvc.perform(get("/api/movies/" + movieAId + "/stream")
                            .header("Authorization", "Bearer " + userToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.hlsAvailable").value(true));

            // Even while remaining background qualities are still TRANSCODING, once master.m3u8 + a ready quality exist, stream is playable!
            MediaItem movieAEntity = mediaRepo.findById(movieAId).orElseThrow();
            movieAEntity.setProcessingStatus("TRANSCODING");
            mediaRepo.save(movieAEntity);
            mockMvc.perform(get("/api/playback/" + movieAId + "/stream")
                            .header("Authorization", "Bearer " + userToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.hlsAvailable").value(true))
                    .andExpect(jsonPath("$.masterPlaylistUrl").value("/api/playback/" + movieAId + "/hls/master.m3u8"));
            mockMvc.perform(get("/api/movies/" + movieAId + "/stream")
                            .header("Authorization", "Bearer " + userToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.hlsAvailable").value(true));

            // Verify single-audio MP4s carrying default 'eng' container tags still honor admin-selected originalLanguage ("Telugu")
            Path movieEngTaggedTeVideo = tempWork.resolve("movie-eng-tagged-te.mp4");
            runTestProcess(List.of(
                    ffmpegBin, "-y",
                    "-f", "lavfi", "-i", "testsrc=duration=2:size=640x360:rate=24",
                    "-f", "lavfi", "-i", "sine=frequency=440:duration=2",
                    "-c:v", "libx264", "-preset", "ultrafast", "-pix_fmt", "yuv420p",
                    "-c:a", "aac", "-ar", "44100", "-ac", "2", "-metadata:s:a:0", "language=eng",
                    movieEngTaggedTeVideo.toString()
            ));
            MvcResult movieDRes = mockMvc.perform(multipart("/api/admin/content/upload")
                            .file(new MockMultipartFile("videoFile", "telugu-movie.mp4", "video/mp4", Files.readAllBytes(movieEngTaggedTeVideo)))
                            .param("title", "Mana Sankaravaraprasad")
                            .param("type", "Movie")
                            .param("genre", "Action")
                            .param("originalLanguage", "Telugu")
                            .param("accessTier", "FREE")
                            .param("published", "true")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isCreated())
                    .andReturn();
            String movieDId = extractMediaId(movieDRes);
            awaitProcessingTerminalState(movieDId, adminToken);

            mockMvc.perform(get("/api/movies/" + movieDId + "/audio-tracks"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.audioTracks", hasSize(1)))
                    .andExpect(jsonPath("$.audioTracks[0].languageCode").value("te"))
                    .andExpect(jsonPath("$.audioTracks[0].languageName").value("Telugu"))
                    .andExpect(jsonPath("$.audioTracks[0].trackName").value("Telugu (Original)"));

            MvcResult movieDMaster = mockMvc.perform(get("/api/playback/" + movieDId + "/hls/master.m3u8")
                            .header("Authorization", "Bearer " + userToken))
                    .andExpect(status().isOk())
                    .andReturn();
            String movieDMasterBody = movieDMaster.getResponse().getContentAsString();
            assertTrue(movieDMasterBody.contains("NAME=\"Telugu (Original)\",LANGUAGE=\"te\""));
            assertFalse(movieDMasterBody.contains("LANGUAGE=\"en\""));

            // Verify stopped timestamp persists across switching to another video and reopening later
            mockMvc.perform(post("/api/playback/start")
                            .header("Authorization", "Bearer " + userToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"profileId":"Person","mediaId":"%s"}
                                    """.formatted(movieDId)))
                    .andExpect(status().isOk());
            mockMvc.perform(put("/api/playback/" + movieDId + "/progress")
                            .header("Authorization", "Bearer " + userToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"profileId":"Person","elapsedSeconds":425,"progress":6,"quality":"Auto","audio":"Telugu (Original)","subs":"Off"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.elapsedSeconds").value(425))
                    .andExpect(jsonPath("$.progress").value(6));

            // User navigates to Movie B and saves progress there
            mockMvc.perform(post("/api/playback/start")
                            .header("Authorization", "Bearer " + userToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"profileId":"Person","mediaId":"%s"}
                                    """.formatted(movieBId)))
                    .andExpect(status().isOk());
            mockMvc.perform(put("/api/playback/" + movieBId + "/progress")
                            .header("Authorization", "Bearer " + userToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"profileId":"Person","elapsedSeconds":60,"progress":2,"quality":"Auto","audio":"Hindi","subs":"Off"}
                                    """))
                    .andExpect(status().isOk());

            // Later reopen of Movie D (and Watch History + Home Continue Watching) restores 425s and 6%
            mockMvc.perform(post("/api/playback/start")
                            .header("Authorization", "Bearer " + userToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"profileId":"Person","mediaId":"%s"}
                                    """.formatted(movieDId)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.elapsedSeconds").value(425))
                    .andExpect(jsonPath("$.progress").value(6));
            mockMvc.perform(get("/api/movies/" + movieDId + "/stream")
                            .param("profileId", "Person")
                            .header("Authorization", "Bearer " + userToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.elapsedSeconds").value(425))
                    .andExpect(jsonPath("$.progress").value(6));
            mockMvc.perform(get("/api/history")
                            .param("profileId", "Person")
                            .header("Authorization", "Bearer " + userToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.media.id == '" + movieDId + "')].elapsedSeconds", hasItem(425)))
                    .andExpect(jsonPath("$[?(@.media.id == '" + movieDId + "')].progress", hasItem(6)));
            mockMvc.perform(get("/api/catalog/home")
                            .param("profileId", "Person")
                            .header("Authorization", "Bearer " + userToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.continueWatching[?(@.id == '" + movieDId + "')].progress", hasItem(6)));

            // Cleanup
            mockMvc.perform(delete("/api/admin/content/" + movieAId).header("Authorization", "Bearer " + adminToken)).andExpect(status().isNoContent());
            mockMvc.perform(delete("/api/admin/content/" + movieBId).header("Authorization", "Bearer " + adminToken)).andExpect(status().isNoContent());
            mockMvc.perform(delete("/api/admin/content/" + movieCId).header("Authorization", "Bearer " + adminToken)).andExpect(status().isNoContent());
            mockMvc.perform(delete("/api/admin/content/" + movieDId).header("Authorization", "Bearer " + adminToken)).andExpect(status().isNoContent());
        } finally {
            org.springframework.util.FileSystemUtils.deleteRecursively(tempWork);
        }
    }

    private void awaitAudioTrackReady(String movieId, Long trackId, String adminToken) throws Exception {
        long deadline = System.currentTimeMillis() + 30_000L;
        while (System.currentTimeMillis() < deadline) {
            MvcResult res = mockMvc.perform(get("/api/admin/movies/" + movieId + "/audio-tracks")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk())
                    .andReturn();
            List<Map<String, Object>> tracks = objectMapper.readValue(
                    res.getResponse().getContentAsString(),
                    new TypeReference<List<Map<String, Object>>>() {});
            Optional<Map<String, Object>> match = tracks.stream()
                    .filter(t -> trackId.equals(((Number) t.get("id")).longValue()))
                    .findFirst();
            if (match.isPresent()) {
                String status = String.valueOf(match.get().get("processingStatus"));
                if ("READY".equals(status)) return;
                if ("FAILED".equals(status)) fail("Replaced audio track failed: " + match.get().get("errorMessage"));
            }
            Thread.sleep(200);
        }
        fail("Timed out waiting for replaced audio track " + trackId);
    }

    private String extractMediaId(MvcResult result) throws Exception {
        Map<String, Object> body = objectMapper.readValue(
                result.getResponse().getContentAsString(),
                new TypeReference<Map<String, Object>>() {});
        @SuppressWarnings("unchecked")
        Map<String, Object> media = (Map<String, Object>) body.get("media");
        return (String) media.get("id");
    }

    private void uploadAudioAndAwaitReady(
            String mediaId,
            String adminToken,
            String filename,
            String contentType,
            byte[] bytes,
            String languageCode,
            String languageName,
            String trackName) throws Exception {
        mockMvc.perform(multipart("/api/admin/content/" + mediaId + "/audio")
                        .file(new MockMultipartFile("file", filename, contentType, bytes))
                        .param("languageCode", languageCode)
                        .param("languageName", languageName)
                        .param("trackName", trackName)
                        .param("defaultTrack", "false")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isCreated());

        long deadline = System.currentTimeMillis() + 30_000L;
        while (System.currentTimeMillis() < deadline) {
            MvcResult res = mockMvc.perform(get("/api/admin/content/" + mediaId + "/media")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk())
                    .andReturn();
            Map<String, Object> map = objectMapper.readValue(
                    res.getResponse().getContentAsString(),
                    new TypeReference<Map<String, Object>>() {});
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> tracks = (List<Map<String, Object>>) map.get("audioTracks");
            Optional<Map<String, Object>> match = tracks.stream()
                    .filter(t -> languageCode.equalsIgnoreCase(String.valueOf(t.get("languageCode"))))
                    .findFirst();
            if (match.isPresent()) {
                String status = String.valueOf(match.get().get("status"));
                if ("READY".equals(status)) {
                    return;
                }
                if ("FAILED".equals(status)) {
                    fail("Audio track " + languageCode + " failed processing");
                }
            }
            Thread.sleep(200);
        }
        fail("Timed out waiting for audio track " + languageCode + " on " + mediaId);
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
                assertEquals("READY", status, "Processing failed: " + map.get("processingError"));
                return map;
            }
            Thread.sleep(250);
        }
        throw new AssertionError("Timed out waiting for FFmpeg processing of " + mediaId);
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
