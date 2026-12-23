package com.campus.lostfound.service;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;

import com.campus.lostfound.dto.LostReportRequest;
import com.campus.lostfound.dto.LostReportResponse;
import com.campus.lostfound.dto.ReportStatusUpdateRequest;
import com.campus.lostfound.entity.Item;
import com.campus.lostfound.entity.ItemStatus;
import com.campus.lostfound.entity.LostReport;
import com.campus.lostfound.entity.LostReportStatus;
import com.campus.lostfound.entity.Role;
import com.campus.lostfound.entity.User;
import com.campus.lostfound.exception.ConflictException;
import com.campus.lostfound.exception.ResourceNotFoundException;
import com.campus.lostfound.repository.ItemRepository;
import com.campus.lostfound.repository.LostReportRepository;
import com.campus.lostfound.repository.UserRepository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LostReportServiceTest {

    @Mock
    private LostReportRepository lostReportRepository;
    @Mock
    private ItemRepository itemRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private FileStorageService fileStorageService;

    private LostReportService service;
    private User owner;
    private User otherStudent;
    private User admin;
    private LostReport existing;

    @BeforeEach
    void setUp() {
        service = new LostReportService(lostReportRepository, itemRepository, userRepository, fileStorageService);
        owner = makeUser(10L, "owner_u", Role.STUDENT);
        otherStudent = makeUser(20L, "other_u", Role.STUDENT);
        admin = makeUser(1L, "campus_admin", Role.ADMIN);

        Item item = new Item();
        item.setId(100L);
        item.setItemName("Blue Wallet");
        item.setCategory("WALLET");
        item.setDescription("Leather wallet with cards");
        item.setStatus(ItemStatus.LOST);
        item.setImagePath("11111111-1111-1111-1111-111111111111.png");

        existing = new LostReport();
        existing.setId(50L);
        existing.setItem(item);
        existing.setReporter(owner);
        existing.setLostLocation("Library");
        existing.setLostDate(LocalDate.now().minusDays(1));
        existing.setReportStatus(LostReportStatus.ACTIVE);
    }

    private User makeUser(Long id, String username, Role role) {
        User u = new User();
        u.setId(id);
        u.setUsername(username);
        u.setFullName(username + " Name");
        u.setRole(role);
        u.setActive(true);
        return u;
    }

    private LostReportRequest validRequest() {
        LostReportRequest req = new LostReportRequest();
        req.setItemName("Black Headphones");
        req.setCategory("electronics");
        req.setDescription("Sony wireless headphones in case");
        req.setColor("Black");
        req.setBrand("Sony");
        req.setLostLocation("Main Block");
        req.setLostDate(LocalDate.now().minusDays(1));
        return req;
    }

    @Test
    void createsItemAndLostReportAtomicallyForAuthenticatedUser() {
        when(userRepository.findByUsernameIgnoreCase("owner_u")).thenReturn(Optional.of(owner));
        when(itemRepository.save(any(Item.class))).thenAnswer(inv -> {
            Item i = inv.getArgument(0);
            i.setId(200L);
            return i;
        });
        when(lostReportRepository.save(any(LostReport.class))).thenAnswer(inv -> {
            LostReport lr = inv.getArgument(0);
            lr.setId(60L);
            return lr;
        });

        LostReportResponse res = service.create(validRequest(), "owner_u");
        assertEquals(60L, res.lostId());
        assertEquals(200L, res.itemId());
        assertEquals("ELECTRONICS", res.category());
        assertEquals(ItemStatus.LOST, res.itemStatus());
        assertEquals(LostReportStatus.ACTIVE, res.reportStatus());
        assertEquals(10L, res.reporterId());
    }

    @Test
    void ownerCanUpdateAndNonOwnerIsDenied() {
        when(lostReportRepository.findByIdWithDetails(50L)).thenReturn(Optional.of(existing));
        when(userRepository.findByUsernameIgnoreCase("other_u")).thenReturn(Optional.of(otherStudent));

        assertThrows(AccessDeniedException.class, () -> service.update(50L, validRequest(), "other_u"));

        when(userRepository.findByUsernameIgnoreCase("owner_u")).thenReturn(Optional.of(owner));
        when(itemRepository.save(any(Item.class))).thenAnswer(inv -> inv.getArgument(0));
        when(lostReportRepository.save(any(LostReport.class))).thenAnswer(inv -> inv.getArgument(0));

        LostReportResponse updated = service.update(50L, validRequest(), "owner_u");
        assertEquals("Black Headphones", updated.itemName());
        assertEquals(10L, updated.reporterId());
    }

    @Test
    void adminCanUpdateStatusAndStudentCannot() {
        ReportStatusUpdateRequest req = new ReportStatusUpdateRequest();
        req.setReportStatus("CLOSED");
        req.setItemStatus("CLOSED");

        when(userRepository.findByUsernameIgnoreCase("owner_u")).thenReturn(Optional.of(owner));
        assertThrows(AccessDeniedException.class, () -> service.updateStatus(50L, req, "owner_u"));

        when(userRepository.findByUsernameIgnoreCase("campus_admin")).thenReturn(Optional.of(admin));
        when(lostReportRepository.findByIdWithDetails(50L)).thenReturn(Optional.of(existing));
        when(itemRepository.save(any(Item.class))).thenAnswer(inv -> inv.getArgument(0));
        when(lostReportRepository.save(any(LostReport.class))).thenAnswer(inv -> inv.getArgument(0));

        LostReportResponse res = service.updateStatus(50L, req, "campus_admin");
        assertEquals(LostReportStatus.CLOSED, res.reportStatus());
        assertEquals(ItemStatus.CLOSED, res.itemStatus());
    }

    @Test
    void deleteBlocksWhenReferencedByClaimsOrMatches() {
        when(userRepository.findByUsernameIgnoreCase("owner_u")).thenReturn(Optional.of(owner));
        when(lostReportRepository.findByIdWithDetails(50L)).thenReturn(Optional.of(existing));
        when(lostReportRepository.countReferencingClaims(50L)).thenReturn(1L);

        assertThrows(ConflictException.class, () -> service.delete(50L, "owner_u"));
        verify(lostReportRepository, never()).delete(any());
        verify(fileStorageService, never()).deleteQuietly(any());
    }

    @Test
    void deleteRemovesReportItemAndImageWhenUnreferenced() {
        when(userRepository.findByUsernameIgnoreCase("owner_u")).thenReturn(Optional.of(owner));
        when(lostReportRepository.findByIdWithDetails(50L)).thenReturn(Optional.of(existing));
        when(lostReportRepository.countReferencingClaims(50L)).thenReturn(0L);
        when(lostReportRepository.countReferencingMatches(50L)).thenReturn(0L);

        service.delete(50L, "owner_u");
        verify(lostReportRepository).delete(existing);
        verify(itemRepository).delete(existing.getItem());
        verify(fileStorageService).deleteQuietly("11111111-1111-1111-1111-111111111111.png");
    }

    @Test
    void uploadImageCleansUpNewFileIfDatabaseSaveFails() {
        MockMultipartFile file = new MockMultipartFile("file", "pic.png", "image/png", new byte[]{1, 2, 3});
        when(userRepository.findByUsernameIgnoreCase("owner_u")).thenReturn(Optional.of(owner));
        when(lostReportRepository.findByIdWithDetails(50L)).thenReturn(Optional.of(existing));
        when(fileStorageService.storeImage(file)).thenReturn("22222222-2222-2222-2222-222222222222.png");
        when(itemRepository.saveAndFlush(any(Item.class))).thenThrow(new RuntimeException("DB error"));

        assertThrows(RuntimeException.class, () -> service.uploadImage(50L, file, "owner_u"));
        verify(fileStorageService).deleteQuietly("22222222-2222-2222-2222-222222222222.png");
        verify(fileStorageService, never()).deleteQuietly("11111111-1111-1111-1111-111111111111.png");
    }

    @Test
    void uploadImageReplacesOldFileAfterSave() {
        MockMultipartFile file = new MockMultipartFile("file", "pic.png", "image/png", new byte[]{1, 2, 3});
        when(userRepository.findByUsernameIgnoreCase("owner_u")).thenReturn(Optional.of(owner));
        when(lostReportRepository.findByIdWithDetails(50L)).thenReturn(Optional.of(existing));
        when(fileStorageService.storeImage(file)).thenReturn("22222222-2222-2222-2222-222222222222.png");
        when(itemRepository.saveAndFlush(any(Item.class))).thenAnswer(inv -> inv.getArgument(0));

        LostReportResponse res = service.uploadImage(50L, file, "owner_u");
        assertEquals("/api/uploads/22222222-2222-2222-2222-222222222222.png", res.imageUrl());
        verify(fileStorageService).deleteQuietly("11111111-1111-1111-1111-111111111111.png");
    }

    @Test
    void missingReportThrowsNotFound() {
        when(lostReportRepository.findByIdWithDetails(999L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.findById(999L));
    }
}
