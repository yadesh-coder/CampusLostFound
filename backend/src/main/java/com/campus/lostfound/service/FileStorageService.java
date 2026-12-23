package com.campus.lostfound.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.campus.lostfound.exception.FileTooLargeException;
import com.campus.lostfound.exception.InvalidFileException;
import com.campus.lostfound.exception.ResourceNotFoundException;

@Service
public class FileStorageService {

    private static final Logger log = LoggerFactory.getLogger(FileStorageService.class);

    public static final long MAX_FILE_SIZE_BYTES = 5L * 1024L * 1024L; // 5 MB

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");
    private static final Map<String, Set<String>> ALLOWED_MIME_BY_EXT = Map.of(
            "jpg", Set.of("image/jpeg"),
            "jpeg", Set.of("image/jpeg"),
            "png", Set.of("image/png"),
            "webp", Set.of("image/webp")
    );
    private static final Pattern SAFE_FILENAME =
            Pattern.compile("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(jpg|jpeg|png|webp)$");

    private final Path uploadDir;

    public FileStorageService(@Value("${app.upload.dir:uploads}") String uploadDir) {
        this.uploadDir = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    public String storeImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidFileException("Image file cannot be empty.");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new FileTooLargeException("Image file must not exceed 5 MB.");
        }

        String originalName = file.getOriginalFilename();
        if (originalName == null || originalName.isBlank()) {
            throw new InvalidFileException("Image filename is missing.");
        }
        String ext = extractExtension(originalName);
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new InvalidFileException("Only JPEG, PNG, and WebP images are allowed.");
        }

        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_MIME_BY_EXT.get(ext).contains(contentType.toLowerCase(Locale.ROOT))) {
            throw new InvalidFileException("Image content type does not match its file extension.");
        }

        validateMagicBytes(file, ext);

        String storedName = UUID.randomUUID() + "." + ext;
        try {
            Files.createDirectories(uploadDir);
            Path target = resolveSafePath(storedName);
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
            return storedName;
        } catch (IOException ex) {
            throw new RuntimeException("Failed to store uploaded image.", ex);
        }
    }

    public Resource loadImage(String filename) {
        if (filename == null || !SAFE_FILENAME.matcher(filename).matches()) {
            throw new ResourceNotFoundException("Image not found.");
        }
        try {
            Path target = resolveSafePath(filename);
            if (!Files.exists(target) || !Files.isReadable(target)) {
                throw new ResourceNotFoundException("Image not found.");
            }
            return new UrlResource(target.toUri());
        } catch (ResourceNotFoundException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ResourceNotFoundException("Image not found.");
        }
    }

    public String detectMediaType(String filename) {
        String ext = extractExtension(filename);
        return switch (ext) {
            case "png" -> "image/png";
            case "webp" -> "image/webp";
            default -> "image/jpeg";
        };
    }

    public void deleteQuietly(String filename) {
        if (filename == null || !SAFE_FILENAME.matcher(filename).matches()) {
            return;
        }
        try {
            Path target = resolveSafePath(filename);
            Files.deleteIfExists(target);
        } catch (Exception ex) {
            log.warn("Could not delete image file {}: {}", filename, ex.getMessage());
        }
    }

    private Path resolveSafePath(String filename) {
        Path target = uploadDir.resolve(filename).normalize();
        if (!target.startsWith(uploadDir)) {
            throw new InvalidFileException("Invalid file path.");
        }
        return target;
    }

    private String extractExtension(String filename) {
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            return "";
        }
        return filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private void validateMagicBytes(MultipartFile file, String ext) {
        byte[] header = new byte[12];
        int read;
        try (InputStream in = file.getInputStream()) {
            read = in.read(header);
        } catch (IOException ex) {
            throw new InvalidFileException("Unable to read uploaded image.");
        }

        boolean valid = switch (ext) {
            case "jpg", "jpeg" -> read >= 3
                    && (header[0] & 0xFF) == 0xFF
                    && (header[1] & 0xFF) == 0xD8
                    && (header[2] & 0xFF) == 0xFF;
            case "png" -> read >= 8
                    && (header[0] & 0xFF) == 0x89
                    && header[1] == 0x50
                    && header[2] == 0x4E
                    && header[3] == 0x47
                    && header[4] == 0x0D
                    && header[5] == 0x0A
                    && header[6] == 0x1A
                    && header[7] == 0x0A;
            case "webp" -> read >= 12
                    && header[0] == 'R' && header[1] == 'I' && header[2] == 'F' && header[3] == 'F'
                    && header[8] == 'W' && header[9] == 'E' && header[10] == 'B' && header[11] == 'P';
            default -> false;
        };

        if (!valid) {
            throw new InvalidFileException("Uploaded file content is not a valid " + ext.toUpperCase(Locale.ROOT) + " image.");
        }
    }
}
