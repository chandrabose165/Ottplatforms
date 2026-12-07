import assert from "node:assert/strict";
import test from "node:test";
import { cineflickApi, setAuthToken } from "../src/api/cineflickApi.js";
import {
  PLAYBACK_SPEEDS,
  GUEST_PREVIEW_LIMIT_SECONDS,
  clearAllPlaybackResumes,
  clearPlaybackResume,
  findActiveSubtitleCue,
  findMatchingAudioOption,
  findMatchingHlsAudioTrackIndex,
  findMatchingNativeAudioTrackIndex,
  formatPlayerTime,
  formatQualityOptionLabel,
  isAudioTrackPlayable,
  loadGuestPreviewProgress,
  loadPlaybackResume,
  loadSubtitleStyle,
  parseWebVttCues,
  resolveActiveSkipSegment,
  resolveAudioLanguageDisplayLabel,
  resolveDurationSeconds,
  resolvePlayableAudioTracks,
  saveGuestPreviewProgress,
  savePlaybackResume,
  saveSubtitleStyle,
} from "../src/utils/videoPlayerHelpers.js";

test("playback speed presets and duration/time formatters behave accurately", () => {
  assert.deepEqual(PLAYBACK_SPEEDS, [0.5, 0.75, 1, 1.25, 1.5, 2]);
  assert.equal(formatPlayerTime(65), "1:05");
  assert.equal(formatPlayerTime(3661), "1:01:01");
  assert.equal(resolveDurationSeconds("2h 15m", 5420), 5420);
  assert.equal(resolveDurationSeconds("1h 30m", null), 5400);
  assert.equal(resolveDurationSeconds("1h 2m 30s", null), 3750);
});

test("WebVTT parser and subtitle synchronization offset match cues accurately", () => {
  const cues = parseWebVttCues(`WEBVTT

1
00:00:10.000 --> 00:00:14.000
Hello viewer!

2
00:00:20.000 --> 00:00:24.000
Second subtitle line.
`);
  assert.equal(cues.length, 2);
  assert.equal(findActiveSubtitleCue(cues, 12, 0)?.text, "Hello viewer!");
  // +2s subtitle delay means 10..14 cue shows during elapsed 12..16
  assert.equal(findActiveSubtitleCue(cues, 15, 2)?.text, "Hello viewer!");
  // -2s subtitle advance means 10..14 cue shows during elapsed 8..12
  assert.equal(findActiveSubtitleCue(cues, 9, -2)?.text, "Hello viewer!");
  assert.equal(findActiveSubtitleCue(cues, 18, 0), null);
});

test("skip intro, recap, and credits render strictly when backend supplies valid timestamps", () => {
  assert.equal(resolveActiveSkipSegment(null, 25, 300), null);
  assert.equal(resolveActiveSkipSegment({}, 25, 300), null);

  const streamWithSkips = {
    recapStartSeconds: 0,
    recapEndSeconds: 20,
    introStartSeconds: 20,
    introEndSeconds: 65,
    creditsStartSeconds: 1800,
  };
  assert.deepEqual(resolveActiveSkipSegment(streamWithSkips, 10, 1900), {
    type: "RECAP",
    label: "Skip Recap",
    targetSeconds: 20,
  });
  assert.deepEqual(resolveActiveSkipSegment(streamWithSkips, 30, 1900), {
    type: "INTRO",
    label: "Skip Intro",
    targetSeconds: 65,
  });
  assert.equal(resolveActiveSkipSegment(streamWithSkips, 120, 1900), null);
  assert.deepEqual(resolveActiveSkipSegment(streamWithSkips, 1820, 1900), {
    type: "CREDITS",
    label: "Skip Credits",
    targetSeconds: 1900,
  });
});

test("quality option labels reflect real backend rendition metadata without inventing fake options", () => {
  const meta = [
    { qualityLabel: "240p", displayLabel: "240p" },
    { qualityLabel: "720p", displayLabel: "720p HD" },
    { qualityLabel: "1080p", displayLabel: "1080p Full HD" },
  ];
  assert.equal(formatQualityOptionLabel("Auto", meta, "720p"), "Auto (720p)");
  assert.equal(formatQualityOptionLabel("720p", meta, ""), "720p HD");
  assert.equal(formatQualityOptionLabel("1080p", meta, ""), "1080p Full HD");
});

test("subtitle appearance preferences persist cleanly", () => {
  const mem = new Map();
  const storage = {
    getItem: (k) => (mem.has(k) ? mem.get(k) : null),
    setItem: (k, v) => mem.set(k, String(v)),
  };
  saveSubtitleStyle(
    { fontSize: "large", color: "yellow", background: "solid" },
    storage,
  );
  assert.deepEqual(loadSubtitleStyle(storage), {
    fontSize: "large",
    color: "yellow",
    background: "solid",
  });
});

test("guest preview progress persists across opens and cannot exceed its 30-second allowance", () => {
  assert.equal(GUEST_PREVIEW_LIMIT_SECONDS, 30);
  const store = new Map();
  const storage = {
    getItem: (key) => (store.has(key) ? store.get(key) : null),
    setItem: (key, value) => store.set(key, String(value)),
  };

  assert.deepEqual(loadGuestPreviewProgress("movie-1", storage), {
    watchedSeconds: 0,
    resumeSeconds: 0,
  });
  assert.deepEqual(
    saveGuestPreviewProgress(
      "movie-1",
      {
        watchedSeconds: 15,
        resumeSeconds: 15,
      },
      storage,
    ),
    {
      watchedSeconds: 15,
      resumeSeconds: 15,
    },
  );
  assert.deepEqual(
    saveGuestPreviewProgress(
      "movie-1",
      {
        watchedSeconds: 24,
        resumeSeconds: 11,
      },
      storage,
    ),
    {
      watchedSeconds: 24,
      resumeSeconds: 11,
    },
  );
  assert.deepEqual(
    saveGuestPreviewProgress(
      "movie-1",
      {
        watchedSeconds: GUEST_PREVIEW_LIMIT_SECONDS + 20,
        resumeSeconds: GUEST_PREVIEW_LIMIT_SECONDS + 20,
      },
      storage,
    ),
    {
      watchedSeconds: GUEST_PREVIEW_LIMIT_SECONDS,
      resumeSeconds: GUEST_PREVIEW_LIMIT_SECONDS,
    },
  );
  assert.deepEqual(loadGuestPreviewProgress("movie-1", storage), {
    watchedSeconds: GUEST_PREVIEW_LIMIT_SECONDS,
    resumeSeconds: GUEST_PREVIEW_LIMIT_SECONDS,
  });
  assert.deepEqual(loadGuestPreviewProgress("movie-2", storage), {
    watchedSeconds: 0,
    resumeSeconds: 0,
  });
});

test("unreadable guest preview progress fails closed", () => {
  const storage = {
    getItem: () => "{invalid",
    setItem: () => {},
  };

  assert.equal(
    loadGuestPreviewProgress("movie-1", storage).watchedSeconds,
    GUEST_PREVIEW_LIMIT_SECONDS,
  );
  assert.equal(
    saveGuestPreviewProgress(
      "movie-1",
      { watchedSeconds: 1, resumeSeconds: 1 },
      storage,
    ),
    null,
  );
});

test("cineflickApi.updateEpisodeTracks saves episode audio/quality/subtitle preferences to backend", async () => {
  const originalFetch = globalThis.fetch;
  const originalLocalStorage = globalThis.localStorage;
  const calls = [];
  const store = new Map();
  globalThis.localStorage = {
    getItem: (k) => (store.has(k) ? store.get(k) : null),
    setItem: (k, v) => store.set(k, String(v)),
    removeItem: (k) => store.delete(k),
  };
  globalThis.fetch = async (url, init = {}) => {
    calls.push({ url: String(url), init });
    return new Response(JSON.stringify({ selectedAudio: "Hindi" }), {
      status: 200,
      headers: { "Content-Type": "application/json" },
    });
  };
  try {
    setAuthToken("ep-jwt");
    const res = await cineflickApi.updateEpisodeTracks(42, {
      profileId: "Person",
      quality: "720p",
      audio: "Hindi",
      subs: "English",
    });
    assert.equal(res.selectedAudio, "Hindi");
    assert.equal(calls.length, 1);
    assert.ok(calls[0].url.endsWith("/api/episodes/42/tracks"));
    assert.equal(calls[0].init.method, "PUT");
    assert.equal(calls[0].init.headers.Authorization, "Bearer ep-jwt");
  } finally {
    setAuthToken("");
    globalThis.fetch = originalFetch;
    globalThis.localStorage = originalLocalStorage;
  }
});

test("multi-audio helpers filter only genuinely ready tracks and match hls.js & Safari tracks accurately", () => {
  const streamInfo = {
    audioTracks: [
      { id: 1, languageCode: "te", languageName: "Telugu", trackName: "Telugu (Original)", status: "READY", available: true },
      { id: 2, languageCode: "hi", languageName: "Hindi", trackName: "Hindi", status: "READY", available: true },
      { id: 3, languageCode: "ta", languageName: "Tamil", trackName: "Tamil", status: "PROCESSING", available: false },
      { id: 4, languageCode: "kn", languageName: "Kannada", trackName: "Kannada", status: "FAILED", available: false },
    ],
  };

  const playable = resolvePlayableAudioTracks(streamInfo);
  assert.equal(playable.length, 2);
  assert.deepEqual(playable.map((t) => t.languageCode), ["te", "hi"]);
  assert.equal(isAudioTrackPlayable({ status: "PENDING" }), false);
  assert.equal(isAudioTrackPlayable({ status: "READY", available: true }), true);

  assert.equal(findMatchingAudioOption(playable, "hi")?.languageName, "Hindi");
  assert.equal(findMatchingAudioOption(playable, "Telugu (Original)")?.languageCode, "te");
  assert.equal(resolveAudioLanguageDisplayLabel(playable, "Telugu (Original)"), "Telugu");

  const hlsTracks = [
    { id: 0, name: "Telugu (Original)", lang: "te" },
    { id: 1, name: "Hindi", lang: "hi" },
  ];
  assert.equal(findMatchingHlsAudioTrackIndex(hlsTracks, "hi", playable), 1);
  assert.equal(findMatchingHlsAudioTrackIndex(hlsTracks, "Telugu", playable), 0);
  assert.equal(findMatchingHlsAudioTrackIndex(hlsTracks, "ml", playable), -1);

  const safariTracks = [
    { label: "Telugu (Original)", language: "te", enabled: true },
    { label: "Hindi", language: "hi", enabled: false },
  ];
  assert.equal(findMatchingNativeAudioTrackIndex(safariTracks, "Hindi", playable), 1);
  assert.equal(findMatchingNativeAudioTrackIndex(safariTracks, "te", playable), 0);
});

test("cineflickApi exposes movie audio-tracks, stream, subtitles, and user playback-preferences endpoints", async () => {
  const originalFetch = globalThis.fetch;
  const originalLocalStorage = globalThis.localStorage;
  const calls = [];
  const store = new Map();
  globalThis.localStorage = {
    getItem: (k) => (store.has(k) ? store.get(k) : null),
    setItem: (k, v) => store.set(k, String(v)),
    removeItem: (k) => store.delete(k),
  };
  globalThis.fetch = async (url, init = {}) => {
    calls.push({ url: String(url), init });
    return new Response(JSON.stringify({ ok: true }), {
      status: 200,
      headers: { "Content-Type": "application/json" },
    });
  };
  try {
    setAuthToken("viewer-jwt");
    await cineflickApi.getMovieAudioTracks("mov-101", "Person");
    await cineflickApi.getMovieSubtitles("mov-101", "Person");
    await cineflickApi.getMovieStream("mov-101", { profileId: "Person", audio: "hi" });
    await cineflickApi.getPlaybackPreferences();
    await cineflickApi.updatePlaybackPreferences({ audioLanguage: "hi", subtitleLanguage: "en" });

    assert.equal(calls.length, 5);
    assert.ok(calls[0].url.includes("/movies/mov-101/audio-tracks"));
    assert.ok(calls[1].url.includes("/movies/mov-101/subtitles"));
    assert.ok(calls[2].url.includes("/movies/mov-101/stream"));
    assert.ok(calls[2].url.includes("audio=hi"));
    assert.ok(calls[3].url.endsWith("/users/me/playback-preferences"));
    assert.equal(calls[4].init.method, "PUT");
    assert.equal(calls[4].init.body, JSON.stringify({ audioLanguage: "hi", subtitleLanguage: "en" }));

    await cineflickApi.getAdminMovieAudioTracks("mov-101");
    await cineflickApi.getAdminMovieAudioStatus("mov-101");
    await cineflickApi.deleteAdminMovieAudioTrack("mov-101", 7);
    await cineflickApi.retryAdminMovieAudioTrack("mov-101", 7);
    assert.equal(calls.length, 9);
    assert.ok(calls[5].url.endsWith("/admin/movies/mov-101/audio-tracks"));
    assert.ok(calls[6].url.endsWith("/admin/movies/mov-101/audio-tracks/status"));
    assert.equal(calls[7].init.method, "DELETE");
    assert.ok(calls[7].url.endsWith("/admin/movies/mov-101/audio-tracks/7"));
    assert.equal(calls[8].init.method, "POST");
    assert.ok(calls[8].url.endsWith("/admin/movies/mov-101/audio-tracks/7/retry"));
  } finally {
    setAuthToken("");
    globalThis.fetch = originalFetch;
    globalThis.localStorage = originalLocalStorage;
  }
});

test("playback resume helpers persist per-profile timestamps across sessions and clear cleanly on reset/logout", () => {
  const store = new Map();
  const mockStorage = {
    get length() { return store.size; },
    key: (i) => Array.from(store.keys())[i] ?? null,
    getItem: (k) => (store.has(k) ? store.get(k) : null),
    setItem: (k, v) => store.set(k, String(v)),
    removeItem: (k) => store.delete(k),
  };

  savePlaybackResume("Person", "admin-101", { elapsedSeconds: 325, progress: 18 }, mockStorage);
  savePlaybackResume("Person", "admin-202", { elapsedSeconds: 90, progress: 5 }, mockStorage);

  const restoredA = loadPlaybackResume("Person", "admin-101", mockStorage);
  assert.equal(restoredA.elapsedSeconds, 325);
  assert.equal(restoredA.progress, 18);

  const restoredB = loadPlaybackResume("Person", "admin-202", mockStorage);
  assert.equal(restoredB.elapsedSeconds, 90);
  assert.equal(restoredB.progress, 5);

  clearPlaybackResume("Person", "admin-101", mockStorage);
  assert.equal(loadPlaybackResume("Person", "admin-101", mockStorage), null);
  assert.equal(loadPlaybackResume("Person", "admin-202", mockStorage).elapsedSeconds, 90);

  clearAllPlaybackResumes(mockStorage);
  assert.equal(loadPlaybackResume("Person", "admin-202", mockStorage), null);
});
