package com.campus.lostfound.service;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import com.campus.lostfound.dto.FoundReportRequest;
import com.campus.lostfound.dto.FoundReportResponse;
import com.campus.lostfound.dto.ReportStatusUpdateRequest;
import com.campus.lostfound.entity.FoundReport;
import com.campus.lostfound.entity.FoundReportStatus;
import com.campus.lostfound.entity.Item;
import com.campus.lostfound.entity.ItemStatus;
import com.campus.lostfound.entity.Role;
import com.campus.lostfound.entity.User;
import com.campus.lostfound.exception.ConflictException;
import com.campus.lostfound.repository.FoundReportRepository;
import com.campus.lostfound.repository.ItemRepository;
import com.campus.lostfound.repository.UserRepository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FoundReportServiceTest {

    @Mock
    private FoundReportRepository foundReportRepository;
    @Mock
    private ItemRepository itemRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private FileStorageService fileStorageService;

    private FoundReportService service;
    private User finder;
    private User otherUser;
    private User admin;
    private FoundReport existing;

    @BeforeEach
    void setUp() {
        service = new FoundReportService(foundReportRepository, itemRepository, userRepository, fileStorageService);
        finder = makeUser(11L, "finder_u", Role.FACULTY);
        otherUser = makeUser(22L, "other_s", Role.STUDENT);
        admin = makeUser(1L, "campus_admin", Role.ADMIN);

        Item item = new Item();
        item.setId(300L);
        item.setItemName("Lab Keys");
        item.setCategory("KEYS");
        item.setDescription("Set of 3 brass keys");
        item.setStatus(ItemStatus.FOUND);

        existing = new FoundReport();
        existing.setId(70L);
        existing.setItem(item);
        existing.setReporter(finder);
        existing.setFoundLocation("Physics Lab");
        existing.setFoundDate(LocalDate.now());
        existing.setReportStatus(FoundReportStatus.ACTIVE);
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

    @Test
    void createsFoundReportWithFoundItemStatus() {
        FoundReportRequest req = new FoundReportRequest();
        req.setItemName("USB Drive");
        req.setCategory("electronics");
        req.setDescription("Silver 64GB USB drive");
        req.setFoundLocation("Auditorium");
        req.setFoundDate(LocalDate.now());

        when(userRepository.findByUsernameIgnoreCase("finder_u")).thenReturn(Optional.of(finder));
        when(itemRepository.save(any(Item.class))).thenAnswer(inv -> {
            Item i = inv.getArgument(0);
            i.setId(301L);
            return i;
        });
        when(foundReportRepository.save(any(FoundReport.class))).thenAnswer(inv -> {
            FoundReport fr = inv.getArgument(0);
            fr.setId(71L);
            return fr;
        });

        FoundReportResponse res = service.create(req, "finder_u");
        assertEquals(71L, res.foundId());
        assertEquals(ItemStatus.FOUND, res.itemStatus());
        assertEquals(FoundReportStatus.ACTIVE, res.reportStatus());
        assertEquals("ELECTRONICS", res.category());
    }

    @Test
    void nonOwnerCannotDeleteAndReferencedReportReturnsConflict() {
        when(userRepository.findByUsernameIgnoreCase("other_s")).thenReturn(Optional.of(otherUser));
        when(foundReportRepository.findByIdWithDetails(70L)).thenReturn(Optional.of(existing));
        assertThrows(AccessDeniedException.class, () -> service.delete(70L, "other_s"));

        when(userRepository.findByUsernameIgnoreCase("finder_u")).thenReturn(Optional.of(finder));
        when(foundReportRepository.countReferencingClaims(70L)).thenReturn(1L);
        assertThrows(ConflictException.class, () -> service.delete(70L, "finder_u"));
    }

    @Test
    void adminCanUpdateFoundStatus() {
        ReportStatusUpdateRequest req = new ReportStatusUpdateRequest();
        req.setReportStatus("CLOSED");
        req.setItemStatus("RETURNED");

        when(userRepository.findByUsernameIgnoreCase("campus_admin")).thenReturn(Optional.of(admin));
        when(foundReportRepository.findByIdWithDetails(70L)).thenReturn(Optional.of(existing));
        when(itemRepository.save(any(Item.class))).thenAnswer(inv -> inv.getArgument(0));
        when(foundReportRepository.save(any(FoundReport.class))).thenAnswer(inv -> inv.getArgument(0));

        FoundReportResponse res = service.updateStatus(70L, req, "campus_admin");
        assertEquals(FoundReportStatus.CLOSED, res.reportStatus());
        assertEquals(ItemStatus.RETURNED, res.itemStatus());
        verify(foundReportRepository).save(existing);
    }
}
