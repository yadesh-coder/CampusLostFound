package com.campus.lostfound.service;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.Resource;
import org.springframework.mock.web.MockMultipartFile;

import com.campus.lostfound.exception.FileTooLargeException;
import com.campus.lostfound.exception.InvalidFileException;
import com.campus.lostfound.exception.ResourceNotFoundException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FileStorageServiceTest {

    @TempDir
    Path tempDir;

    private static final byte[] VALID_PNG = new byte[]{
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D
    };
    private static final byte[] VALID_JPEG = new byte[]{
            (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10
    };
    private static final byte[] VALID_WEBP = new byte[]{
            'R', 'I', 'F', 'F', 0x00, 0x00, 0x00, 0x00, 'W', 'E', 'B', 'P'
    };

    @Test
    void storesLoadsAndDeletesValidImages() {
        FileStorageService svc = new FileStorageService(tempDir.toString());

        String png = svc.storeImage(new MockMultipartFile("file", "pic.png", "image/png", VALID_PNG));
        assertTrue(png.endsWith(".png"));
        assertTrue(Files.exists(tempDir.resolve(png)));
        Resource loaded = svc.loadImage(png);
        assertTrue(loaded.exists());
        assertEquals("image/png", svc.detectMediaType(png));

        svc.deleteQuietly(png);
        assertFalse(Files.exists(tempDir.resolve(png)));

        String jpg = svc.storeImage(new MockMultipartFile("file", "photo.jpg", "image/jpeg", VALID_JPEG));
        assertTrue(jpg.endsWith(".jpg"));
        assertEquals("image/jpeg", svc.detectMediaType(jpg));

        String webp = svc.storeImage(new MockMultipartFile("file", "item.webp", "image/webp", VALID_WEBP));
        assertTrue(webp.endsWith(".webp"));
        assertEquals("image/webp", svc.detectMediaType(webp));
    }

    @Test
    void rejectsSpoofedExtensionAndContent() {
        FileStorageService svc = new FileStorageService(tempDir.toString());
        MockMultipartFile spoofed = new MockMultipartFile(
                "file", "malware.png", "image/png", "not-an-image".getBytes());
        assertThrows(InvalidFileException.class, () -> svc.storeImage(spoofed));
    }

    @Test
    void rejectsDisallowedExtensionAndMimeMismatch() {
        FileStorageService svc = new FileStorageService(tempDir.toString());
        MockMultipartFile txt = new MockMultipartFile(
                "file", "note.txt", "text/plain", "hello".getBytes());
        assertThrows(InvalidFileException.class, () -> svc.storeImage(txt));

        MockMultipartFile mismatch = new MockMultipartFile(
                "file", "pic.png", "image/jpeg", VALID_PNG);
        assertThrows(InvalidFileException.class, () -> svc.storeImage(mismatch));
    }

    @Test
    void rejectsOversizedFile() {
        FileStorageService svc = new FileStorageService(tempDir.toString());
        byte[] tooBig = new byte[(int) FileStorageService.MAX_FILE_SIZE_BYTES + 1];
        System.arraycopy(VALID_PNG, 0, tooBig, 0, VALID_PNG.length);
        MockMultipartFile file = new MockMultipartFile("file", "huge.png", "image/png", tooBig);
        assertThrows(FileTooLargeException.class, () -> svc.storeImage(file));
    }

    @Test
    void rejectsPathTraversalOnLoad() {
        FileStorageService svc = new FileStorageService(tempDir.toString());
        assertThrows(ResourceNotFoundException.class, () -> svc.loadImage("../application.properties"));
        assertThrows(ResourceNotFoundException.class, () -> svc.loadImage("..\\secret.txt"));
        assertThrows(ResourceNotFoundException.class, () -> svc.loadImage("not-a-uuid.png"));
    }
}
