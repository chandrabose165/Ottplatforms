package backend.demo.service;

import backend.demo.entity.AudioTrack;
import backend.demo.entity.SubtitleTrack;
import backend.demo.entity.VideoQuality;
import backend.demo.exception.ApiException;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class FfmpegMediaService {

    private static final Pattern SRT_TIMESTAMP_LINE = Pattern.compile(
            "^(\\d{1,2}:\\d{2}:\\d{2}),(\\d{3})\\s+-->\\s+(\\d{1,2}:\\d{2}:\\d{2}),(\\d{3})(.*)$");
    private static final Pattern VTT_TIMESTAMP_LINE = Pattern.compile(
            "^(\\d{1,2}:)?\\d{2}:\\d{2}[.,]\\d{3}\\s+-->\\s+(\\d{1,2}:)?\\d{2}:\\d{2}[.,]\\d{3}");

    private static final Map<String, String> LANGUAGE_NAMES = Map.ofEntries(
            Map.entry("en", "English"), Map.entry("eng", "English"),
            Map.entry("te", "Telugu"), Map.entry("tel", "Telugu"),
            Map.entry("hi", "Hindi"), Map.entry("hin", "Hindi"),
            Map.entry("ta", "Tamil"), Map.entry("tam", "Tamil"),
            Map.entry("kn", "Kannada"), Map.entry("kan", "Kannada"),
            Map.entry("ml", "Malayalam"), Map.entry("mal", "Malayalam"),
            Map.entry("bn", "Bengali"), Map.entry("ben", "Bengali"),
            Map.entry("mr", "Marathi"), Map.entry("mar", "Marathi"),
            Map.entry("pa", "Punjabi"), Map.entry("pan", "Punjabi"),
            Map.entry("es", "Spanish"), Map.entry("spa", "Spanish"),
            Map.entry("fr", "French"), Map.entry("fra", "French"),
            Map.entry("de", "German"), Map.entry("deu", "German"),
            Map.entry("ja", "Japanese"), Map.entry("jpn", "Japanese"),
            Map.entry("ko", "Korean"), Map.entry("kor", "Korean"),
            Map.entry("zh", "Chinese"), Map.entry("zho", "Chinese"),
            Map.entry("ar", "Arabic"), Map.entry("ara", "Arabic"),
            Map.entry("pt", "Portuguese"), Map.entry("por", "Portuguese"),
            Map.entry("it", "Italian"), Map.entry("ita", "Italian"),
            Map.entry("und", "Original")
    );

    private static final Map<String, String> THREE_TO_TWO_CODE = Map.ofEntries(
            Map.entry("eng", "en"), Map.entry("english", "en"),
            Map.entry("tel", "te"), Map.entry("telugu", "te"),
            Map.entry("hin", "hi"), Map.entry("hindi", "hi"),
            Map.entry("tam", "ta"), Map.entry("tamil", "ta"),
            Map.entry("kan", "kn"), Map.entry("kannada", "kn"),
            Map.entry("mal", "ml"), Map.entry("malayalam", "ml"),
            Map.entry("ben", "bn"), Map.entry("bengali", "bn"),
            Map.entry("mar", "mr"), Map.entry("marathi", "mr"),
            Map.entry("pan", "pa"), Map.entry("punjabi", "pa"),
            Map.entry("spa", "es"), Map.entry("spanish", "es"),
            Map.entry("fra", "fr"), Map.entry("french", "fr"),
            Map.entry("deu", "de"), Map.entry("german", "de"),
            Map.entry("jpn", "ja"), Map.entry("japanese", "ja"),
            Map.entry("kor", "ko"), Map.entry("korean", "ko"),
            Map.entry("zho", "zh"), Map.entry("chinese", "zh"),
            Map.entry("ara", "ar"), Map.entry("arabic", "ar"),
            Map.entry("por", "pt"), Map.entry("portuguese", "pt"),
            Map.entry("ita", "it"), Map.entry("italian", "it")
    );

    private static final List<QualityRung> QUALITY_LADDER = List.of(
            new QualityRung("240p", "240p", 426, 240, 450),
            new QualityRung("360p", "360p", 640, 360, 800),
            new QualityRung("480p", "480p", 854, 480, 1400),
            new QualityRung("720p", "720p HD", 1280, 720, 2800),
            new QualityRung("1080p", "1080p Full HD", 1920, 1080, 5000),
            new QualityRung("1440p", "1440p 2K", 2560, 1440, 9000),
            new QualityRung("2160p", "2160p 4K UHD", 3840, 2160, 16000)
    );

    public record QualityRung(String label, String displayLabel, int maxWidth, int maxHeight, int bitrateKbps) {}

    public record ProbedAudioStream(
            int streamIndex,
            int audioOrder,
            String languageCode,
            String languageName,
            String codec,
            String channels,
            int channelCount,
            int sampleRate,
            double durationSeconds) {}

    public record ProbedSubtitleStream(int streamIndex, String languageCode, String languageName, String codec) {}

    public record MediaProbeResult(
            int width,
            int height,
            String videoCodec,
            String audioCodec,
            long videoBitrate,
            String frameRate,
            int durationSeconds,
            List<ProbedAudioStream> audioStreams,
            List<ProbedSubtitleStream> subtitleStreams
    ) {}

    private final ObjectMapper objectMapper;
    private final String ffmpegExecutable;
    private final String ffprobeExecutable;
    private final int hlsSegmentSeconds;
    private final String ffmpegPreset;
    private final int ffmpegCrf;

    public FfmpegMediaService(
            ObjectMapper objectMapper,
            @Value("${app.media.ffmpeg-path:ffmpeg}") String ffmpegPath,
            @Value("${app.media.ffprobe-path:ffprobe}") String ffprobePath,
            @Value("${app.media.hls-segment-seconds:4}") int hlsSegmentSeconds,
            @Value("${app.media.ffmpeg-preset:veryfast}") String ffmpegPreset,
            @Value("${app.media.ffmpeg-crf:22}") int ffmpegCrf) {
        this.objectMapper = objectMapper;
        this.ffmpegExecutable = resolveBinary(ffmpegPath, "ffmpeg");
        this.ffprobeExecutable = resolveBinary(ffprobePath, "ffprobe");
        this.hlsSegmentSeconds = Math.max(2, hlsSegmentSeconds);
        this.ffmpegPreset = (ffmpegPreset != null && !ffmpegPreset.isBlank()) ? ffmpegPreset : "veryfast";
        this.ffmpegCrf = Math.min(35, Math.max(16, ffmpegCrf));
    }

    public MediaProbeResult probeMedia(Path videoFile) {
        String json = runCommand(List.of(
                ffprobeExecutable,
                "-v", "quiet",
                "-print_format", "json",
                "-show_format",
                "-show_streams",
                videoFile.toAbsolutePath().toString()
        ), 60);

        JsonNode root;
        try {
            root = objectMapper.readTree(json);
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Uploaded video is corrupted or unreadable by FFprobe");
        }

        JsonNode streams = root.path("streams");
        if (!streams.isArray() || streams.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Uploaded file contains no valid media streams");
        }

        int width = 0;
        int height = 0;
        String videoCodec = null;
        String audioCodec = null;
        long videoBitrate = 0;
        String frameRate = null;
        double durationSec = root.path("format").path("duration").asDouble(0.0);

        List<ProbedAudioStream> audioStreams = new ArrayList<>();
        List<ProbedSubtitleStream> subtitleStreams = new ArrayList<>();
        int audioOrder = 0;

        for (JsonNode stream : streams) {
            String codecType = stream.path("codec_type").asText("");
            if ("video".equals(codecType) && videoCodec == null) {
                width = stream.path("width").asInt(0);
                height = stream.path("height").asInt(0);
                videoCodec = stream.path("codec_name").asText("unknown");
                videoBitrate = parseLongSafe(stream.path("bit_rate").asText("0"));
                if (videoBitrate <= 0) {
                    videoBitrate = parseLongSafe(root.path("format").path("bit_rate").asText("0"));
                }
                frameRate = formatFrameRate(stream.path("r_frame_rate").asText(""));
                if (durationSec <= 0) {
                    durationSec = stream.path("duration").asDouble(0.0);
                }
            } else if ("audio".equals(codecType)) {
                String codec = stream.path("codec_name").asText("aac");
                if (audioCodec == null) audioCodec = codec;
                int ch = stream.path("channels").asInt(2);
                int sampleRate = stream.path("sample_rate").asInt(48000);
                double audioDur = stream.path("duration").asDouble(durationSec);
                String channels = ch >= 6 ? "5.1" : (ch == 1 ? "Mono" : "2.0");
                String rawLang = stream.path("tags").path("language").asText("");
                String langCode = normalizeLanguageCode(rawLang, "und");
                String langName = stream.path("tags").path("title").asText("");
                if (langName.isBlank()) {
                    langName = resolveLanguageName(langCode, null);
                }
                audioStreams.add(new ProbedAudioStream(
                        stream.path("index").asInt(0),
                        audioOrder++,
                        langCode,
                        langName,
                        codec,
                        channels,
                        ch,
                        sampleRate,
                        audioDur
                ));
            } else if ("subtitle".equals(codecType)) {
                String codec = stream.path("codec_name").asText("");
                if (Set.of("subrip", "srt", "webvtt", "ass", "ssa", "mov_text").contains(codec.toLowerCase(Locale.ROOT))) {
                    String rawLang = stream.path("tags").path("language").asText("en");
                    String langCode = normalizeLanguageCode(rawLang, "en");
                    String langName = resolveLanguageName(langCode, stream.path("tags").path("title").asText(null));
                    subtitleStreams.add(new ProbedSubtitleStream(
                            stream.path("index").asInt(0),
                            langCode,
                            langName,
                            codec
                    ));
                }
            }
        }

        if (width <= 0 || height <= 0 || videoCodec == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "No valid video stream detected in uploaded file");
        }

        return new MediaProbeResult(
                width,
                height,
                videoCodec,
                audioCodec != null ? audioCodec : "none",
                videoBitrate,
                frameRate != null ? frameRate : "24",
                (int) Math.max(1, Math.round(durationSec)),
                audioStreams,
                subtitleStreams
        );
    }

    public ProbedAudioStream probeAudio(Path audioFile) {
        String json = runCommand(List.of(
                ffprobeExecutable,
                "-v", "quiet",
                "-print_format", "json",
                "-show_format",
                "-show_streams",
                audioFile.toAbsolutePath().toString()
        ), 30);

        JsonNode root;
        try {
            root = objectMapper.readTree(json);
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Uploaded audio file is corrupted or unreadable");
        }

        double formatDuration = root.path("format").path("duration").asDouble(0.0);
        for (JsonNode stream : root.path("streams")) {
            if ("audio".equals(stream.path("codec_type").asText(""))) {
                int ch = stream.path("channels").asInt(2);
                int sampleRate = stream.path("sample_rate").asInt(48000);
                double audioDur = stream.path("duration").asDouble(formatDuration);
                if (audioDur <= 0.0) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "Uploaded audio file has zero or invalid duration");
                }
                String channels = ch >= 6 ? "5.1" : (ch == 1 ? "Mono" : "2.0");
                return new ProbedAudioStream(
                        stream.path("index").asInt(0),
                        0,
                        normalizeLanguageCode(stream.path("tags").path("language").asText(""), "und"),
                        "Audio",
                        stream.path("codec_name").asText("aac"),
                        channels,
                        ch,
                        sampleRate,
                        audioDur
                );
            }
        }
        throw new ApiException(HttpStatus.BAD_REQUEST, "No valid audio stream found in uploaded audio file");
    }

    public void validateAudioDurationSync(double audioDurationSeconds, Integer targetMovieDurationSeconds) {
        if (targetMovieDurationSeconds == null || targetMovieDurationSeconds <= 0 || audioDurationSeconds <= 0) {
            return;
        }
        if (targetMovieDurationSeconds >= 10 && audioDurationSeconds < targetMovieDurationSeconds * 0.5) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    String.format(Locale.US,
                            "Audio duration (%.1fs) is too short compared to movie duration (%ds) and cannot be synchronized",
                            audioDurationSeconds, targetMovieDurationSeconds));
        }
    }

    public List<QualityRung> resolveTargetRungs(int sourceWidth, int sourceHeight) {
        List<QualityRung> supported = new ArrayList<>();
        for (QualityRung rung : QUALITY_LADDER) {
            if (sourceHeight >= rung.maxHeight() || sourceWidth >= rung.maxWidth()) {
                int[] dims = computeEvenScaledDimensions(sourceWidth, sourceHeight, rung.maxWidth(), rung.maxHeight());
                supported.add(new QualityRung(rung.label(), rung.displayLabel(), dims[0], dims[1], rung.bitrateKbps()));
            }
        }
        if (supported.isEmpty()) {
            int evenW = Math.max(2, (sourceWidth / 2) * 2);
            int evenH = Math.max(2, (sourceHeight / 2) * 2);
            String label = evenH + "p";
            supported.add(new QualityRung(label, label, evenW, evenH, 500));
        }
        return supported;
    }

    public boolean isVideoCompatibleForCopy(MediaProbeResult probe) {
        if (probe == null || probe.videoCodec() == null) {
            return false;
        }
        return "h264".equalsIgnoreCase(probe.videoCodec().trim());
    }

    public void packageVideoCopyRendition(Path sourceVideo, Path outputDir) {
        try {
            Files.createDirectories(outputDir);
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to create quality output directory");
        }
        Path playlist = outputDir.resolve("index.m3u8");
        Path segments = outputDir.resolve("seg_%03d.ts");

        runCommand(List.of(
                ffmpegExecutable,
                "-y",
                "-i", sourceVideo.toAbsolutePath().toString(),
                "-map", "0:v:0",
                "-an",
                "-c:v", "copy",
                "-avoid_negative_ts", "make_zero",
                "-f", "hls",
                "-hls_time", String.valueOf(hlsSegmentSeconds),
                "-hls_playlist_type", "vod",
                "-hls_flags", "independent_segments",
                "-hls_segment_filename", segments.toAbsolutePath().toString(),
                playlist.toAbsolutePath().toString()
        ), 600);
    }

    public void transcodeVideoRendition(Path sourceVideo, Path outputDir, QualityRung rung) {
        try {
            Files.createDirectories(outputDir);
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to create quality output directory");
        }
        Path playlist = outputDir.resolve("index.m3u8");
        Path segments = outputDir.resolve("seg_%03d.ts");

        String filter = String.format(
                "scale=%d:%d:force_original_aspect_ratio=decrease,scale=trunc(iw/2)*2:trunc(ih/2)*2,setpts=PTS-STARTPTS",
                rung.maxWidth(), rung.maxHeight());
        String keyframeExpr = "expr:gte(t,n_forced*" + hlsSegmentSeconds + ")";

        runCommand(List.of(
                ffmpegExecutable,
                "-y",
                "-i", sourceVideo.toAbsolutePath().toString(),
                "-map", "0:v:0",
                "-an",
                "-vf", filter,
                "-c:v", "libx264",
                "-preset", ffmpegPreset,
                "-crf", String.valueOf(ffmpegCrf),
                "-maxrate", rung.bitrateKbps() + "k",
                "-bufsize", (rung.bitrateKbps() * 2) + "k",
                "-pix_fmt", "yuv420p",
                "-force_key_frames", keyframeExpr,
                "-sc_threshold", "0",
                "-avoid_negative_ts", "make_zero",
                "-f", "hls",
                "-hls_time", String.valueOf(hlsSegmentSeconds),
                "-hls_playlist_type", "vod",
                "-hls_flags", "independent_segments",
                "-hls_segment_filename", segments.toAbsolutePath().toString(),
                playlist.toAbsolutePath().toString()
        ), 3600);
    }

    public boolean isCompatibleForCopy(ProbedAudioStream audio, Integer targetDurationSeconds) {
        if (audio == null) return false;
        boolean codecOk = "aac".equalsIgnoreCase(audio.codec());
        boolean rateOk = audio.sampleRate() == 48000 || audio.sampleRate() == 44100;
        boolean channelsOk = audio.channelCount() > 0 && audio.channelCount() <= 2;
        boolean durationMatches = targetDurationSeconds == null || targetDurationSeconds <= 0
                || (audio.durationSeconds() > 0 && Math.abs(audio.durationSeconds() - targetDurationSeconds) <= 0.5);
        return codecOk && rateOk && channelsOk && durationMatches;
    }

    public void transcodeEmbeddedAudio(Path sourceVideo, ProbedAudioStream stream, Path outputDir) {
        List<String> baseArgs = List.of(
                ffmpegExecutable,
                "-y",
                "-i", sourceVideo.toAbsolutePath().toString(),
                "-map", "0:" + stream.streamIndex(),
                "-vn"
        );
        if (isCompatibleForCopy(stream, null)) {
            try {
                packageAudioCopyPlaylist(baseArgs, outputDir);
                if (isValidVodHlsPlaylist(outputDir.resolve("index.m3u8"))) {
                    return;
                }
            } catch (RuntimeException ignored) {
                // Fall back to deterministic AAC transcode
            }
        }
        List<String> transcodeArgs = new ArrayList<>(baseArgs);
        transcodeArgs.add("-af");
        transcodeArgs.add("aresample=async=1:first_pts=0");
        prepareAudioPlaylist(transcodeArgs, outputDir);
    }

    public void transcodeExternalAudio(
            Path audioFile, ProbedAudioStream probed, Integer targetDurationSeconds, Path outputDir) {
        validateAudioDurationSync(probed.durationSeconds(), targetDurationSeconds);
        List<String> baseArgs = List.of(
                ffmpegExecutable,
                "-y",
                "-i", audioFile.toAbsolutePath().toString(),
                "-vn"
        );
        if (isCompatibleForCopy(probed, targetDurationSeconds)) {
            try {
                packageAudioCopyPlaylist(baseArgs, outputDir);
                if (isValidVodHlsPlaylist(outputDir.resolve("index.m3u8"))) {
                    return;
                }
            } catch (RuntimeException ignored) {
                // Fall back to deterministic AAC transcode
            }
        }
        List<String> args = new ArrayList<>(baseArgs);
        if (targetDurationSeconds != null && targetDurationSeconds > 0) {
            args.add("-af");
            args.add("aresample=async=1:first_pts=0,apad");
            args.add("-t");
            args.add(String.valueOf(targetDurationSeconds));
        } else {
            args.add("-af");
            args.add("aresample=async=1:first_pts=0");
        }
        prepareAudioPlaylist(args, outputDir);
    }

    public boolean isValidVodHlsPlaylist(Path playlistPath) {
        if (playlistPath == null || !Files.exists(playlistPath) || !Files.isRegularFile(playlistPath)) {
            return false;
        }
        try {
            String content = Files.readString(playlistPath, StandardCharsets.UTF_8);
            if (!content.contains("#EXTM3U") || !content.contains("#EXT-X-ENDLIST")) {
                return false;
            }
            Path parent = playlistPath.getParent();
            boolean hasSegment = false;
            for (String line : content.split("\n")) {
                String trimmed = line.trim();
                if (!trimmed.isEmpty() && !trimmed.startsWith("#")) {
                    Path seg = parent.resolve(trimmed).normalize();
                    if (!seg.startsWith(parent) || !Files.exists(seg) || Files.size(seg) == 0) {
                        return false;
                    }
                    hasSegment = true;
                }
            }
            return hasSegment;
        } catch (IOException ex) {
            return false;
        }
    }

    public void extractEmbeddedSubtitleVtt(Path sourceVideo, int streamIndex, Path outputVtt) {
        try {
            Files.createDirectories(outputVtt.getParent());
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to create subtitle directory");
        }
        runCommand(List.of(
                ffmpegExecutable,
                "-y",
                "-i", sourceVideo.toAbsolutePath().toString(),
                "-map", "0:" + streamIndex,
                "-f", "webvtt",
                outputVtt.toAbsolutePath().toString()
        ), 60);
    }

    public void extractThumbnail(Path sourceVideo, Path outputJpg, int durationSeconds) {
        try {
            Files.createDirectories(outputJpg.getParent());
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to create thumbnail directory");
        }
        int seekSec = durationSeconds >= 4 ? Math.min(durationSeconds / 4, 10) : 0;
        try {
            runCommand(List.of(
                    ffmpegExecutable,
                    "-y",
                    "-ss", String.valueOf(seekSec),
                    "-i", sourceVideo.toAbsolutePath().toString(),
                    "-frames:v", "1",
                    "-q:v", "2",
                    outputJpg.toAbsolutePath().toString()
            ), 60);
        } catch (RuntimeException ex) {
            if (seekSec > 0) {
                runCommand(List.of(
                        ffmpegExecutable,
                        "-y",
                        "-i", sourceVideo.toAbsolutePath().toString(),
                        "-frames:v", "1",
                        "-q:v", "2",
                        outputJpg.toAbsolutePath().toString()
                ), 60);
            } else {
                throw ex;
            }
        }
    }

    public void extractHeroPreviewClip(Path sourceVideo, Path outputMp4, int durationSeconds) {
        try {
            Files.createDirectories(outputMp4.getParent());
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to create preview directory");
        }
        Path tempOut = outputMp4.resolveSibling("hero_preview.tmp.mp4");
        int seekSec = durationSeconds >= 25 ? Math.min(durationSeconds / 5, 12) : 0;
        int clipSeconds = durationSeconds > 0 ? Math.min(15, Math.max(4, durationSeconds - seekSec)) : 15;
        try {
            runHeroPreviewFfmpeg(sourceVideo, tempOut, seekSec, clipSeconds);
        } catch (RuntimeException ex) {
            if (seekSec > 0) {
                runHeroPreviewFfmpeg(sourceVideo, tempOut, 0, Math.min(15, Math.max(4, durationSeconds)));
            } else {
                throw ex;
            }
        }
        try {
            Files.move(tempOut, outputMp4, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException ex) {
            try {
                Files.move(tempOut, outputMp4, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException moveEx) {
                throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to finalize preview clip");
            }
        }
    }

    public void extractGuestPreviewClip(Path sourceVideo, Path outputMp4, int durationSeconds) {
        try {
            Files.createDirectories(outputMp4.getParent());
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to create preview directory");
        }
        Path tempOut = outputMp4.resolveSibling("guest_preview.tmp.mp4");
        int clipSeconds = durationSeconds > 0 ? Math.min(30, durationSeconds) : 30;
        List<String> cmd = new ArrayList<>();
        cmd.add(ffmpegExecutable);
        cmd.addAll(List.of(
                "-y",
                "-i", sourceVideo.toAbsolutePath().toString(),
                "-t", String.valueOf(clipSeconds),
                "-map", "0:v:0",
                "-map", "0:a:0?",
                "-vf", "scale='min(1280,iw)':-2,scale=trunc(iw/2)*2:trunc(ih/2)*2",
                "-c:v", "libx264",
                "-preset", ffmpegPreset,
                "-crf", "24",
                "-pix_fmt", "yuv420p",
                "-c:a", "aac",
                "-b:a", "128k",
                "-ac", "2",
                "-movflags", "+faststart",
                tempOut.toAbsolutePath().toString()
        ));
        runCommand(cmd, 180);
        try {
            Files.move(tempOut, outputMp4, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException ex) {
            try {
                Files.move(tempOut, outputMp4, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException moveEx) {
                throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to finalize guest preview clip");
            }
        }
    }

    private void runHeroPreviewFfmpeg(Path sourceVideo, Path outputMp4, int seekSec, int clipSeconds) {
        List<String> cmd = new ArrayList<>();
        cmd.add(ffmpegExecutable);
        cmd.add("-y");
        if (seekSec > 0) {
            cmd.add("-ss");
            cmd.add(String.valueOf(seekSec));
        }
        cmd.addAll(List.of(
                "-i", sourceVideo.toAbsolutePath().toString(),
                "-t", String.valueOf(clipSeconds),
                "-an",
                "-vf", "scale='min(1280,iw)':-2,scale=trunc(iw/2)*2:trunc(ih/2)*2",
                "-c:v", "libx264",
                "-preset", ffmpegPreset,
                "-crf", "24",
                "-pix_fmt", "yuv420p",
                "-movflags", "+faststart",
                outputMp4.toAbsolutePath().toString()
        ));
        runCommand(cmd, 120);
    }

    public String convertAndValidateSubtitleToVtt(String rawContent, String format) {
        if (rawContent == null || rawContent.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Subtitle file is empty");
        }
        String normalized = rawContent
                .replace("\uFEFF", "")
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .trim();
        if (normalized.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Subtitle file contains no cues");
        }

        String lowerFmt = format != null ? format.trim().toLowerCase(Locale.ROOT) : "vtt";
        if ("vtt".equals(lowerFmt) || normalized.startsWith("WEBVTT")) {
            if (!normalized.startsWith("WEBVTT")) {
                normalized = "WEBVTT\n\n" + normalized;
            }
            if (!hasTimestampCue(normalized)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid WebVTT file: no valid subtitle timestamps found");
            }
            return normalized + "\n";
        }

        if ("srt".equals(lowerFmt)) {
            String[] blocks = normalized.split("\\n\\s*\\n");
            StringBuilder out = new StringBuilder("WEBVTT\n\n");
            int convertedCount = 0;
            for (String block : blocks) {
                String[] lines = block.split("\n");
                List<String> outLines = new ArrayList<>();
                boolean foundTime = false;
                for (int i = 0; i < lines.length; i++) {
                    String line = lines[i].trim();
                    if (!foundTime && i == 0 && line.matches("^\\d+$")) {
                        continue;
                    }
                    Matcher m = SRT_TIMESTAMP_LINE.matcher(line);
                    if (m.matches()) {
                        outLines.add(m.group(1) + "." + m.group(2) + " --> " + m.group(3) + "." + m.group(4) + m.group(5));
                        foundTime = true;
                    } else if (foundTime) {
                        outLines.add(lines[i]);
                    }
                }
                if (foundTime) {
                    convertedCount++;
                    for (String l : outLines) {
                        out.append(l).append('\n');
                    }
                    out.append('\n');
                }
            }
            if (convertedCount == 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid SRT subtitle file: no valid SRT timestamp cues found");
            }
            return out.toString();
        }

        throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported subtitle format: " + format);
    }

    public String buildSubtitleHlsPlaylist(String vttRelativeRef, int durationSeconds) {
        int dur = Math.max(10, durationSeconds);
        return "#EXTM3U\n"
                + "#EXT-X-VERSION:3\n"
                + "#EXT-X-TARGETDURATION:" + dur + "\n"
                + "#EXT-X-MEDIA-SEQUENCE:0\n"
                + "#EXT-X-PLAYLIST-TYPE:VOD\n"
                + "#EXTINF:" + dur + ".000,\n"
                + vttRelativeRef + "\n"
                + "#EXT-X-ENDLIST\n";
    }

    public String generateMasterPlaylist(
            List<VideoQuality> readyQualities,
            List<AudioTrack> readyAudioTracks,
            List<SubtitleTrack> readySubtitles) {
        StringBuilder sb = new StringBuilder("#EXTM3U\n#EXT-X-VERSION:3\n#EXT-X-INDEPENDENT-SEGMENTS\n\n");

        boolean hasAudioGroup = !readyAudioTracks.isEmpty();
        if (hasAudioGroup) {
            boolean defaultEmitted = false;
            for (int i = 0; i < readyAudioTracks.size(); i++) {
                AudioTrack track = readyAudioTracks.get(i);
                boolean isDefault = (track.isDefaultTrack() && !defaultEmitted)
                        || (!defaultEmitted && i == 0 && readyAudioTracks.stream().noneMatch(AudioTrack::isDefaultTrack));
                if (isDefault) defaultEmitted = true;
                sb.append(String.format(
                        "#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID=\"audio-group\",NAME=\"%s\",LANGUAGE=\"%s\",AUTOSELECT=YES,DEFAULT=%s,URI=\"%s\"\n",
                        escapeAttr(track.getTrackName()),
                        escapeAttr(track.getLanguageCode()),
                        isDefault ? "YES" : "NO",
                        "a_" + track.getId() + "/index.m3u8"
                ));
            }
            sb.append('\n');
        }

        boolean hasSubsGroup = !readySubtitles.isEmpty();
        if (hasSubsGroup) {
            for (SubtitleTrack sub : readySubtitles) {
                sb.append(String.format(
                        "#EXT-X-MEDIA:TYPE=SUBTITLES,GROUP-ID=\"subs-group\",NAME=\"%s\",LANGUAGE=\"%s\",AUTOSELECT=YES,DEFAULT=%s,FORCED=NO,URI=\"%s\"\n",
                        escapeAttr(sub.getDisplayName()),
                        escapeAttr(sub.getLanguageCode()),
                        sub.isDefaultTrack() ? "YES" : "NO",
                        "sub_" + sub.getId() + "/sub.m3u8"
                ));
            }
            sb.append('\n');
        }

        for (VideoQuality q : readyQualities) {
            long bandwidth = (q.getBitrateKbps() + 128L) * 1000L;
            sb.append("#EXT-X-STREAM-INF:BANDWIDTH=").append(bandwidth)
                    .append(",RESOLUTION=").append(q.getWidth()).append('x').append(q.getHeight())
                    .append(",CODECS=\"avc1.4d401f,mp4a.40.2\"");
            if (hasAudioGroup) {
                sb.append(",AUDIO=\"audio-group\"");
            }
            if (hasSubsGroup) {
                sb.append(",SUBTITLES=\"subs-group\"");
            }
            sb.append('\n');
            sb.append("v_").append(q.getQualityLabel()).append("/index.m3u8\n");
        }

        return sb.toString();
    }

    public String normalizeLanguageCode(String rawCode, String fallback) {
        if (rawCode == null || rawCode.isBlank()) return fallback;
        String clean = rawCode.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z-]", "");
        if (clean.isBlank()) return fallback;
        return THREE_TO_TWO_CODE.getOrDefault(clean, clean.length() > 8 ? clean.substring(0, 8) : clean);
    }

    public String resolveLanguageName(String code, String providedName) {
        if (providedName != null && !providedName.isBlank()) {
            return providedName.trim();
        }
        String norm = normalizeLanguageCode(code, "en");
        return LANGUAGE_NAMES.getOrDefault(norm, norm.toUpperCase(Locale.ROOT));
    }

    private void packageAudioCopyPlaylist(List<String> baseCmd, Path outputDir) {
        try {
            Files.createDirectories(outputDir);
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to create audio HLS directory");
        }
        Path playlist = outputDir.resolve("index.m3u8");
        Path segments = outputDir.resolve("seg_%03d.ts");

        List<String> cmd = new ArrayList<>(baseCmd);
        cmd.addAll(List.of(
                "-c:a", "copy",
                "-avoid_negative_ts", "make_zero",
                "-f", "hls",
                "-hls_time", String.valueOf(hlsSegmentSeconds),
                "-hls_playlist_type", "vod",
                "-hls_flags", "independent_segments",
                "-hls_segment_filename", segments.toAbsolutePath().toString(),
                playlist.toAbsolutePath().toString()
        ));
        runCommand(cmd, 300);
    }

    private void prepareAudioPlaylist(List<String> baseCmd, Path outputDir) {
        try {
            Files.createDirectories(outputDir);
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to create audio HLS directory");
        }
        Path playlist = outputDir.resolve("index.m3u8");
        Path segments = outputDir.resolve("seg_%03d.ts");

        List<String> cmd = new ArrayList<>(baseCmd);
        cmd.addAll(List.of(
                "-c:a", "aac",
                "-b:a", "128k",
                "-ac", "2",
                "-ar", "48000",
                "-avoid_negative_ts", "make_zero",
                "-f", "hls",
                "-hls_time", String.valueOf(hlsSegmentSeconds),
                "-hls_playlist_type", "vod",
                "-hls_flags", "independent_segments",
                "-hls_segment_filename", segments.toAbsolutePath().toString(),
                playlist.toAbsolutePath().toString()
        ));
        runCommand(cmd, 300);
    }

    private int[] computeEvenScaledDimensions(int srcW, int srcH, int maxW, int maxH) {
        double scale = Math.min((double) maxW / srcW, (double) maxH / srcH);
        scale = Math.min(scale, 1.0);
        int w = Math.max(2, ((int) Math.round(srcW * scale) / 2) * 2);
        int h = Math.max(2, ((int) Math.round(srcH * scale) / 2) * 2);
        return new int[]{w, h};
    }

    private boolean hasTimestampCue(String content) {
        for (String line : content.split("\n")) {
            if (VTT_TIMESTAMP_LINE.matcher(line.trim()).find()) {
                return true;
            }
        }
        return false;
    }

    private String formatFrameRate(String raw) {
        if (raw == null || raw.isBlank()) return "24";
        if (raw.contains("/")) {
            String[] parts = raw.split("/");
            try {
                double num = Double.parseDouble(parts[0]);
                double den = Double.parseDouble(parts[1]);
                if (den > 0) {
                    double fps = num / den;
                    return (fps == Math.rint(fps)) ? String.valueOf((int) fps) : String.format(Locale.US, "%.2f", fps);
                }
            } catch (NumberFormatException ignored) {
                return raw;
            }
        }
        return raw;
    }

    private long parseLongSafe(String raw) {
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException ex) {
            return 0L;
        }
    }

    private String escapeAttr(String value) {
        return value == null ? "" : value.replace("\"", "").replace("\n", " ");
    }

    private String runCommand(List<String> command, int timeoutSeconds) {
        ProcessBuilder pb = new ProcessBuilder(command);
        pb.redirectErrorStream(true);
        try {
            Process proc = pb.start();
            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (output.length() < 65536) {
                        output.append(line).append('\n');
                    }
                }
            }
            boolean finished = proc.waitFor(timeoutSeconds, TimeUnit.SECONDS);
            if (!finished) {
                proc.destroyForcibly();
                throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Media processing timed out");
            }
            if (proc.exitValue() != 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        "FFmpeg processing failed: " + tail(output.toString(), 400));
            }
            return output.toString();
        } catch (ApiException ex) {
            throw ex;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Media processing interrupted");
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to run FFmpeg/FFprobe binary: " + ex.getMessage());
        }
    }

    private String tail(String text, int maxChars) {
        if (text == null || text.length() <= maxChars) return text == null ? "" : text.trim();
        return text.substring(text.length() - maxChars).trim();
    }

    private String resolveBinary(String configured, String name) {
        if (configured != null && !configured.isBlank() && !configured.equals(name)) {
            return configured;
        }
        String localAppData = System.getenv("LOCALAPPDATA");
        if (localAppData != null) {
            Path wingetPkgs = Paths.get(localAppData, "Microsoft", "WinGet", "Packages");
            if (Files.isDirectory(wingetPkgs)) {
                try (var stream = Files.walk(wingetPkgs, 4)) {
                    Optional<Path> found = stream
                            .filter(p -> p.getFileName().toString().equalsIgnoreCase(name + ".exe"))
                            .findFirst();
                    if (found.isPresent()) {
                        return found.get().toAbsolutePath().toString();
                    }
                } catch (IOException ignored) {
                    // fall back to PATH binary name
                }
            }
        }
        return name;
    }
}
