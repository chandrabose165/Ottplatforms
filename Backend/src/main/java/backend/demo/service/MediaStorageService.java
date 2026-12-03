package backend.demo.service;

import backend.demo.exception.ApiException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class MediaStorageService {

    private static final Set<String> ALLOWED_VIDEO_EXTENSIONS = Set.of("mp4", "mkv", "webm", "mov", "avi", "m4v");
    private static final Set<String> ALLOWED_AUDIO_EXTENSIONS = Set.of("mp3", "aac", "m4a", "wav", "flac", "ogg", "opus", "ec3", "ac3");
    private static final Set<String> ALLOWED_SUBTITLE_EXTENSIONS = Set.of("srt", "vtt");
    private static final Set<String> ALLOWED_POSTER_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");

    private final Path storageRoot;
    private final long maxVideoSizeBytes;
    private final long maxAudioSizeBytes;
    private final long maxSubtitleSizeBytes;

    public MediaStorageService(
            @Value("${app.media.storage-dir:./data/media}") String storageDir,
            @Value("${app.media.max-video-size-bytes:2147483648}") long maxVideoSizeBytes,
            @Value("${app.media.max-audio-size-bytes:524288000}") long maxAudioSizeBytes,
            @Value("${app.media.max-subtitle-size-bytes:10485760}") long maxSubtitleSizeBytes) {
        this.storageRoot = Paths.get(storageDir).toAbsolutePath().normalize();
        this.maxVideoSizeBytes = maxVideoSizeBytes;
        this.maxAudioSizeBytes = maxAudioSizeBytes;
        this.maxSubtitleSizeBytes = maxSubtitleSizeBytes;
        try {
            Files.createDirectories(this.storageRoot);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to initialize media storage directory", ex);
        }
    }

    public Path getStorageRoot() {
        return storageRoot;
    }

    public String storeVideoSource(String mediaId, MultipartFile file) {
        String ext = validateUpload(file, ALLOWED_VIDEO_EXTENSIONS, maxVideoSizeBytes, "video");
        Path rel = Paths.get(sanitizeSegment(mediaId), "source", "original." + ext);
        return saveMultipart(file, rel);
    }

    public String storePoster(String mediaId, MultipartFile file) {
        String ext = validateUpload(file, ALLOWED_POSTER_EXTENSIONS, 15L * 1024 * 1024, "poster");
        Path rel = Paths.get(sanitizeSegment(mediaId), "poster", "poster_" + UUID.randomUUID().toString().substring(0, 8) + "." + ext);
        return saveMultipart(file, rel);
    }

    public String storeBackdrop(String mediaId, MultipartFile file) {
        String ext = validateUpload(file, ALLOWED_POSTER_EXTENSIONS, 20L * 1024 * 1024, "backdrop");
        Path rel = Paths.get(sanitizeSegment(mediaId), "backdrop", "backdrop_" + UUID.randomUUID().toString().substring(0, 8) + "." + ext);
        return saveMultipart(file, rel);
    }

    public String storeThumbnail(String mediaId, MultipartFile file) {
        String ext = validateUpload(file, ALLOWED_POSTER_EXTENSIONS, 15L * 1024 * 1024, "thumbnail");
        Path rel = Paths.get(sanitizeSegment(mediaId), "thumbnail", "thumbnail_" + UUID.randomUUID().toString().substring(0, 8) + "." + ext);
        return saveMultipart(file, rel);
    }

    public String storeTrailer(String mediaId, MultipartFile file) {
        String ext = validateUpload(file, ALLOWED_VIDEO_EXTENSIONS, maxVideoSizeBytes, "trailer");
        Path rel = Paths.get(sanitizeSegment(mediaId), "trailer", "trailer_" + UUID.randomUUID().toString().substring(0, 8) + "." + ext);
        return saveMultipart(file, rel);
    }

    public String storeEntityImage(String assetFolder, String prefix, MultipartFile file) {
        String ext = validateUpload(file, ALLOWED_POSTER_EXTENSIONS, 15L * 1024 * 1024, prefix);
        Path rel = Paths.get(sanitizeSegment(assetFolder), "poster", sanitizeSegment(prefix) + "_" + UUID.randomUUID().toString().substring(0, 8) + "." + ext);
        return saveMultipart(file, rel);
    }

    public Path resolvePosterOutput(String mediaId, String filename) {
        return resolveSafe(sanitizeSegment(mediaId) + "/poster/" + sanitizeSegment(filename));
    }

    public Path resolveHeroPreviewOutput(String assetKey) {
        return resolveSafe(sanitizeSegment(assetKey) + "/preview/hero_preview.mp4");
    }

    public Path resolveGuestPreviewOutput(String assetKey) {
        return resolveSafe(sanitizeSegment(assetKey) + "/preview/guest_preview.mp4");
    }

    public boolean heroPreviewExists(String assetKey) {
        if (assetKey == null || assetKey.isBlank()) return false;
        try {
            Path path = resolveHeroPreviewOutput(assetKey);
            return Files.exists(path) && Files.isRegularFile(path) && Files.size(path) > 0;
        } catch (Exception ex) {
            return false;
        }
    }

    public boolean guestPreviewExists(String assetKey) {
        if (assetKey == null || assetKey.isBlank()) return false;
        try {
            Path path = resolveGuestPreviewOutput(assetKey);
            return Files.exists(path) && Files.isRegularFile(path) && Files.size(path) > 0;
        } catch (Exception ex) {
            return false;
        }
    }

    public String storeAudioSource(String mediaId, String languageCode, MultipartFile file) {
        String ext = validateUpload(file, ALLOWED_AUDIO_EXTENSIONS, maxAudioSizeBytes, "audio");
        String safeLang = sanitizeSegment(languageCode.toLowerCase(Locale.ROOT));
        String name = safeLang + "_" + UUID.randomUUID().toString().substring(0, 8) + "." + ext;
        Path rel = Paths.get(sanitizeSegment(mediaId), "audio", name);
        return saveMultipart(file, rel);
    }

    public String storeSubtitleText(String mediaId, String languageCode, String vttContent) {
        String safeLang = sanitizeSegment(languageCode.toLowerCase(Locale.ROOT));
        String name = safeLang + "_" + UUID.randomUUID().toString().substring(0, 8) + ".vtt";
        Path rel = Paths.get(sanitizeSegment(mediaId), "subtitles", name);
        Path target = resolveSafe(rel.toString());
        try {
            Files.createDirectories(target.getParent());
            Files.writeString(target, vttContent, StandardCharsets.UTF_8);
            return normalizeRelative(rel);
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to save subtitle file");
        }
    }

    public String validateSubtitleUpload(MultipartFile file) {
        return validateUpload(file, ALLOWED_SUBTITLE_EXTENSIONS, maxSubtitleSizeBytes, "subtitle");
    }

    public Path resolveMediaHlsDir(String mediaId) {
        return resolveSafe(sanitizeSegment(mediaId) + "/hls");
    }

    public Path resolveSafe(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid media path");
        }
        String cleaned = relativePath.replace('\\', '/').replaceAll("^/+", "");
        if (cleaned.contains("..")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Path traversal is not allowed");
        }
        Path resolved = storageRoot.resolve(cleaned).normalize();
        if (!resolved.startsWith(storageRoot)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Access denied");
        }
        return resolved;
    }

    public Resource loadAsResource(String relativePath) {
        Path path = resolveSafe(relativePath);
        if (!Files.exists(path) || !Files.isRegularFile(path)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Media asset not found");
        }
        return new FileSystemResource(path);
    }

    public String readText(String relativePath) {
        Path path = resolveSafe(relativePath);
        if (!Files.exists(path) || !Files.isRegularFile(path)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Subtitle file not found");
        }
        try {
            return Files.readString(path, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to read media file");
        }
    }

    public void deleteRelativePath(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) return;
        try {
            Path path = resolveSafe(relativePath);
            if (Files.isDirectory(path)) {
                deleteDirectoryRecursively(path);
            } else {
                Files.deleteIfExists(path);
            }
        } catch (Exception ignored) {
            // Best-effort cleanup
        }
    }

    public void deleteMediaDirectory(String mediaId) {
        if (mediaId == null || mediaId.isBlank()) return;
        try {
            Path dir = resolveSafe(sanitizeSegment(mediaId));
            deleteDirectoryRecursively(dir);
        } catch (Exception ignored) {
            // Best-effort cleanup
        }
    }

    public void deleteDirectoryRecursively(Path dir) throws IOException {
        if (dir == null || !Files.exists(dir)) return;
        Files.walkFileTree(dir, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                Files.deleteIfExists(file);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path d, IOException exc) throws IOException {
                Files.deleteIfExists(d);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    public String toRelativePath(Path absolutePath) {
        Path normalized = absolutePath.toAbsolutePath().normalize();
        if (!normalized.startsWith(storageRoot)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Path outside storage root");
        }
        return normalizeRelative(storageRoot.relativize(normalized));
    }

    private String saveMultipart(MultipartFile file, Path relativePath) {
        Path target = resolveSafe(relativePath.toString());
        try {
            Files.createDirectories(target.getParent());
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
            return normalizeRelative(relativePath);
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to store uploaded file");
        }
    }

    private String validateUpload(MultipartFile file, Set<String> allowedExts, long maxBytes, String kind) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Uploaded " + kind + " file is empty");
        }
        if (file.getSize() > maxBytes) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Uploaded " + kind + " exceeds maximum allowed size");
        }
        String original = file.getOriginalFilename();
        if (original == null || original.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Uploaded " + kind + " filename is missing");
        }
        String ext = extractExtension(original);
        if (!allowedExts.contains(ext)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Unsupported " + kind + " format '." + ext + "'. Supported: " + String.join(", ", allowedExts));
        }
        return ext;
    }

    private String extractExtension(String filename) {
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) return "";
        return filename.substring(dot + 1).trim().toLowerCase(Locale.ROOT);
    }

    private String sanitizeSegment(String value) {
        if (value == null || value.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid identifier");
        }
        String cleaned = value.trim().replaceAll("[^a-zA-Z0-9._-]", "_");
        if (cleaned.isBlank() || cleaned.contains("..")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid identifier");
        }
        return cleaned;
    }

    private String normalizeRelative(Path rel) {
        return rel.toString().replace('\\', '/');
    }
}
